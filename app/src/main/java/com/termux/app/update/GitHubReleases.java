package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.OmaTermInfo;
import com.termux.app.update.UpdateException.Reason;
import com.termux.shared.logger.Logger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/** Finds the APK releases of the official repository. */
final class GitHubReleases implements ReleaseSource {

    private static final String LOG_TAG = "GitHubReleases";

    static final String RELEASES_URL = "https://api.github.com/repos/fsilverio-dev/omaterm/releases?per_page=50";
    private static final String DOWNLOAD_URL = OmaTermInfo.GITHUB_REPO_URL + "/releases/download/";

    /** The order of the releases is not trusted, so the manifests of this many recent ones are compared. */
    static final int MAX_MANIFESTS = 20;
    private static final int MAX_RELEASES_BYTES = 8 * 1024 * 1024;
    private static final int MAX_NOTES_LENGTH = 100 * 1000;

    private final HttpRequests mRequests;

    GitHubReleases(@NonNull HttpClient client) {
        // Release files are redirected to another host.
        mRequests = new HttpRequests(client, true);
    }

    @NonNull
    static String getAssetUrl(@NonNull String tag, @NonNull String file) {
        return DOWNLOAD_URL + tag + "/" + file;
    }

    @NonNull
    @Override
    public CheckResult findUpdate(@NonNull InstalledApp app, @NonNull HttpRequests.Operation operation) throws UpdateException {
        String json = mRequests.getText(RELEASES_URL, "application/vnd.github+json", MAX_RELEASES_BYTES,
            Reason.SERVER, operation);

        AvailableUpdate newest = null;
        int rejected = 0;
        int manifests = 0;
        try {
            JSONArray releases = new JSONArray(json);
            for (int i = 0; i < releases.length() && manifests < MAX_MANIFESTS; i++) {
                JSONObject release = releases.getJSONObject(i);
                if (release.getBoolean("draft")) continue;

                Map<String, Long> assets = getAssets(release);
                // Source-only releases have none.
                if (!assets.containsKey(ReleaseManifest.FILE_NAME)) continue;
                manifests++;

                String tag = release.getString("tag_name");
                try {
                    AvailableUpdate update = getUpdate(app, release, tag, assets, operation);
                    if (update != null && (newest == null || update.manifest.versionCode > newest.manifest.versionCode))
                        newest = update;
                } catch (UpdateException e) {
                    // One bad release must not hide the others. Anything else, like being offline, would be a wrong result.
                    if (e.reason != Reason.INVALID_MANIFEST) throw e;
                    Logger.logWarn(LOG_TAG, "Ignoring release " + tag + ": " + e.getMessage());
                    rejected++;
                }
            }
        } catch (JSONException e) {
            throw new UpdateException(Reason.INVALID_RESPONSE, "Invalid list of releases: " + e.getMessage(), e);
        }
        return new CheckResult(newest, rejected);
    }

    /** Get the sizes of the completely uploaded files of a release. */
    @NonNull
    private static Map<String, Long> getAssets(@NonNull JSONObject release) throws JSONException {
        Map<String, Long> sizes = new HashMap<>();
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if ("uploaded".equals(asset.optString("state", "uploaded")))
                sizes.put(asset.getString("name"), asset.getLong("size"));
        }
        return sizes;
    }

    @Nullable
    private AvailableUpdate getUpdate(@NonNull InstalledApp app, @NonNull JSONObject release, @NonNull String tag,
                                      @NonNull Map<String, Long> assets, @NonNull HttpRequests.Operation operation) throws UpdateException {
        // Becomes a part of the URL. The manifest must have the same tag.
        if (!tag.matches("v[0-9A-Za-z.-]+"))
            throw new UpdateException(Reason.INVALID_MANIFEST, "Unexpected tag");

        ReleaseManifest manifest = ReleaseManifest.parse(mRequests.getText(getAssetUrl(tag, ReleaseManifest.FILE_NAME),
            "application/octet-stream", ReleaseManifest.MAX_BYTES, Reason.SERVER, operation), app.pinnedCertificate);
        if (!manifest.tag.equals(tag))
            throw new UpdateException(Reason.INVALID_MANIFEST, "The manifest is for " + manifest.tag);
        if (manifest.versionCode <= app.versionCode) return null;

        ReleaseManifest.Apk apk = manifest.select(app);
        if (apk == null) return null;
        Long size = assets.get(apk.file);
        if (size == null || size != apk.size)
            throw new UpdateException(Reason.INVALID_MANIFEST, "The release does not have the file " + apk.file);

        String notes = release.isNull("body") ? "" : release.optString("body");
        if (notes.length() > MAX_NOTES_LENGTH) notes = notes.substring(0, MAX_NOTES_LENGTH);
        return new AvailableUpdate(manifest, apk, getAssetUrl(tag, apk.file), true, notes, release.optBoolean("prerelease"));
    }

}
