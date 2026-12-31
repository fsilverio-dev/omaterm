package com.termux.app.update;

import androidx.annotation.NonNull;

import com.termux.app.update.UpdateException.Reason;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Finds the release that the {@code latest.json} of a private HTTPS server refers to. Check docs/releasing.md for the
 * format. All files must have the origin of the server, so redirects are not followed.
 */
final class PrivateReleases implements ReleaseSource {

    static final String INDEX_NAME = "latest.json";

    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_INDEX_BYTES = 16 * 1024;

    private final HttpsUrl mServer;
    private final HttpRequests mRequests;

    PrivateReleases(@NonNull HttpClient client, @NonNull HttpsUrl server) {
        mServer = server.asDirectory();
        mRequests = new HttpRequests(client, false);
    }

    @NonNull
    @Override
    public CheckResult findUpdate(@NonNull InstalledApp app, @NonNull HttpRequests.Operation operation) throws UpdateException {
        String index = mRequests.getText(mServer + INDEX_NAME, "application/json", MAX_INDEX_BYTES,
            Reason.MISSING_INDEX, operation);
        HttpsUrl manifestUrl = getManifestUrl(index);

        ReleaseManifest manifest = ReleaseManifest.parse(mRequests.getText(manifestUrl.toString(), "application/json",
            ReleaseManifest.MAX_BYTES, Reason.SERVER, operation), app.pinnedCertificate);
        // The files of a version never change, so each one has its own directory.
        if (!manifestUrl.toString().endsWith("/" + manifest.tag + "/" + ReleaseManifest.FILE_NAME))
            throw new UpdateException(Reason.INVALID_MANIFEST, "The manifest of " + manifest.tag + " is at " + manifestUrl);
        if (manifest.versionCode <= app.versionCode) return new CheckResult(null, 0);

        ReleaseManifest.Apk apk = manifest.select(app);
        if (apk == null) return new CheckResult(null, 0);
        HttpsUrl apkUrl = manifestUrl.resolve(apk.file);
        if (apkUrl == null) throw new UpdateException(Reason.INVALID_MANIFEST, "Invalid APK path " + apk.file);
        return new CheckResult(new AvailableUpdate(manifest, apk, apkUrl.toString(), false, "", false), 0);
    }

    @NonNull
    private HttpsUrl getManifestUrl(@NonNull String json) throws UpdateException {
        Object reference;
        try {
            JSONTokener tokener = new JSONTokener(json);
            Object root = tokener.nextValue();
            if (!(root instanceof JSONObject) || tokener.nextClean() != 0) throw new JSONException("not a single JSON object");
            JSONObject index = (JSONObject) root;
            if (!Integer.valueOf(SCHEMA_VERSION).equals(index.get("schemaVersion")))
                throw new JSONException("unsupported schemaVersion");
            reference = index.get("manifest");
        } catch (JSONException e) {
            throw new UpdateException(Reason.INVALID_INDEX, "Invalid " + INDEX_NAME + ": " + e.getMessage(), e);
        }

        HttpsUrl url = reference instanceof String ? mServer.resolve((String) reference) : null;
        if (url == null)
            throw new UpdateException(Reason.INVALID_INDEX, "Not a manifest on the same server: " + reference);
        return url;
    }

}
