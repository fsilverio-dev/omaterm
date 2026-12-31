package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.update.UpdateException.Reason;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code omaterm-release-manifest.json} of a release, created by {@code distribution/release.py}. Check
 * docs/releasing.md for its format. It is not signed, so {@link ApkVerifier} checks the APK itself after the download.
 */
public final class ReleaseManifest {

    public static final String FILE_NAME = "omaterm-release-manifest.json";
    /** The maximum size to download. */
    static final int MAX_BYTES = 256 * 1024;
    public static final String APPLICATION_ID = "com.termux";
    static final String ABI_UNIVERSAL = "universal";
    static final Set<String> ABIS = Collections.unmodifiableSet(new HashSet<>(
        Arrays.asList("arm64-v8a", "armeabi-v7a", "x86_64", "x86")));

    private static final int SCHEMA_VERSION = 1;
    private static final long MIN_VERSION_CODE = 100001;
    private static final long MAX_VERSION_CODE = 2100000000;
    private static final long MAX_APK_SIZE = 1024L * 1024 * 1024;
    private static final String SHA256_PATTERN = "[0-9a-f]{64}";

    @NonNull public final String releaseVersion;
    @NonNull public final String tag;
    public final long versionCode;
    @NonNull public final String termuxVersionName;
    @NonNull private final List<Variant> mVariants;

    private ReleaseManifest(@NonNull String releaseVersion, @NonNull String tag, long versionCode,
                            @NonNull String termuxVersionName, @NonNull List<Variant> variants) {
        this.releaseVersion = releaseVersion;
        this.tag = tag;
        this.versionCode = versionCode;
        this.termuxVersionName = termuxVersionName;
        mVariants = variants;
    }

    private static final class Variant {
        final String id;
        final long minSdk;
        final long maxSdk;
        final List<Apk> apks;

        Variant(String id, long minSdk, long maxSdk, List<Apk> apks) {
            this.id = id;
            this.minSdk = minSdk;
            this.maxSdk = maxSdk;
            this.apks = apks;
        }
    }

    public static final class Apk {
        @NonNull public final String variant;
        @NonNull public final String abi;
        @NonNull public final String file;
        public final long size;
        @NonNull public final String sha256;

        Apk(@NonNull String variant, @NonNull String abi, @NonNull String file, long size, @NonNull String sha256) {
            this.variant = variant;
            this.abi = abi;
            this.file = file;
            this.size = size;
            this.sha256 = sha256;
        }
    }

    /** Parse a manifest, and reject it if anything is missing, unexpected or for another certificate. */
    @NonNull
    static ReleaseManifest parse(@NonNull String json, @NonNull String pinnedCertificate) throws UpdateException {
        try {
            JSONTokener tokener = new JSONTokener(json);
            Object root = tokener.nextValue();
            require(root instanceof JSONObject && tokener.nextClean() == 0, "not a single JSON object");
            JSONObject manifest = (JSONObject) root;

            // First, since nothing else is known about other versions.
            require(getInteger(manifest, "schemaVersion") == SCHEMA_VERSION, "unsupported schemaVersion");
            require(APPLICATION_ID.equals(getString(manifest, "applicationId", ".+")), "another applicationId");
            require(pinnedCertificate.equals(getString(manifest, "signingCertificateSha256", SHA256_PATTERN)),
                "another signing certificate");

            String releaseVersion = getString(manifest, "releaseVersion", "[0-9]+\\.[0-9]+\\.[0-9]+(-[0-9A-Za-z.-]+)?");
            String tag = getString(manifest, "tag", ".+");
            require(tag.equals("v" + releaseVersion), "tag does not match releaseVersion");
            long versionCode = getInteger(manifest, "versionCode");
            require(versionCode >= MIN_VERSION_CODE && versionCode <= MAX_VERSION_CODE, "versionCode out of range");
            getString(manifest, "commit", "[0-9a-f]{40}");

            return new ReleaseManifest(releaseVersion, tag, versionCode,
                getString(manifest, "termuxVersionName", ".+"), parseVariants(manifest.getJSONArray("variants")));
        } catch (JSONException e) {
            throw new UpdateException(Reason.INVALID_MANIFEST, "Invalid manifest: " + e.getMessage(), e);
        }
    }

    @NonNull
    private static List<Variant> parseVariants(@NonNull JSONArray array) throws JSONException {
        List<Variant> variants = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject variant = array.getJSONObject(i);
            String id = getString(variant, "id", "[0-9a-z-]+");
            require(ids.add(id), "duplicate variant " + id);

            long minSdk = getInteger(variant, "minSdk");
            // Must be present, and null for no limit.
            long maxSdk = variant.get("maxSdk") == JSONObject.NULL ? Long.MAX_VALUE : getInteger(variant, "maxSdk");
            require(minSdk > 0 && minSdk <= maxSdk, "invalid SDK range");
            variants.add(new Variant(id, minSdk, maxSdk, parseApks(id, variant.getJSONArray("apks"))));
        }
        require(!variants.isEmpty(), "no variants");
        return variants;
    }

    @NonNull
    private static List<Apk> parseApks(@NonNull String variant, @NonNull JSONArray array) throws JSONException {
        List<Apk> apks = new ArrayList<>();
        Set<String> abis = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject apk = array.getJSONObject(i);
            String abi = getString(apk, "abi", ".+");
            require(ABIS.contains(abi) || ABI_UNIVERSAL.equals(abi), "unknown ABI " + abi);
            require(abis.add(abi), "duplicate ABI " + abi);
            long size = getInteger(apk, "size");
            require(size > 0 && size <= MAX_APK_SIZE, "invalid size");
            // The name becomes a part of the download URL.
            apks.add(new Apk(variant, abi, getString(apk, "file", "[0-9A-Za-z][0-9A-Za-z._-]*\\.apk"), size,
                getString(apk, "sha256", SHA256_PATTERN)));
        }
        require(!apks.isEmpty(), "no APKs");
        return apks;
    }

    // The getters of JSONObject convert between numbers and strings, so the types are checked here.

    private static long getInteger(@NonNull JSONObject object, @NonNull String name) throws JSONException {
        Object value = object.get(name);
        require(value instanceof Integer || value instanceof Long, name + " is not an integer");
        return ((Number) value).longValue();
    }

    @NonNull
    private static String getString(@NonNull JSONObject object, @NonNull String name, @NonNull String pattern) throws JSONException {
        Object value = object.get(name);
        require(value instanceof String && ((String) value).matches(pattern), "invalid " + name);
        return (String) value;
    }

    private static void require(boolean condition, @NonNull String message) throws JSONException {
        if (!condition) throw new JSONException(message);
    }

    /**
     * Get the APK that can update {@code app}, or {@code null} if there is none. It has the same bootstrap variant
     * and ABI, since the installed packages in {@code $PREFIX} are kept and depend on both.
     */
    @Nullable
    public Apk select(@NonNull InstalledApp app) {
        for (Variant variant : mVariants) {
            if (!variant.id.equals(app.variant) || app.sdk < variant.minSdk || app.sdk > variant.maxSdk) continue;

            Apk universal = null;
            for (Apk apk : variant.apks) {
                if (apk.abi.equals(app.abi)) return apk;
                if (apk.abi.equals(ABI_UNIVERSAL)) universal = apk;
            }
            // Android chooses the ABI of a universal APK, so it must be the one that is already used.
            return app.isAbiPreferred && ABIS.contains(app.abi) ? universal : null;
        }
        return null;
    }

}
