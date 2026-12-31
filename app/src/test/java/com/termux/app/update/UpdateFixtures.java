package com.termux.app.update;

import com.termux.app.update.ApkInspector.ApkInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.robolectric.RuntimeEnvironment;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executor;

/** Synthetic releases, and replacements for the network, the Android package inspection and threads. */
public final class UpdateFixtures {

    public static final String CERTIFICATE = repeat("ab", 32);
    public static final String OTHER_CERTIFICATE = repeat("cd", 32);
    public static final String VARIANT_7 = "apt-android-7";
    public static final String VARIANT_5 = "apt-android-5";
    /** Not an APK, since {@link FakeInspector} does not read it. */
    public static final byte[] APK = repeat("synthetic apk ", 20000).getBytes(StandardCharsets.UTF_8);

    private static final String[] ABIS = {"arm64-v8a", "armeabi-v7a", "x86_64", "x86", "universal"};

    private UpdateFixtures() {}

    static String repeat(String text, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) result.append(text);
        return result.toString();
    }

    public static InstalledApp installedApp() {
        return installedApp(VARIANT_7, "arm64-v8a", true, 34, CERTIFICATE);
    }

    static InstalledApp installedApp(String variant, String abi, boolean isAbiPreferred, int sdk, String signer) {
        return new InstalledApp("com.termux", 100001, "0.4.0", variant, abi, isAbiPreferred, sdk,
            Collections.singleton(signer), CERTIFICATE);
    }

    static String fileName(String version, String variant, String abi) {
        return "omaterm_" + version + "_" + (VARIANT_7.equals(variant) ? "android-7-and-newer" : "android-5-and-6") +
            "_" + abi + ".apk";
    }

    private static JSONObject variant(String version, String id, int minSdk, Object maxSdk) throws JSONException {
        JSONArray apks = new JSONArray();
        for (String abi : ABIS) {
            apks.put(new JSONObject().put("abi", abi).put("file", fileName(version, id, abi)).put("size", APK.length)
                .put("sha256", Digests.toHex(Digests.newSha256().digest(APK))));
        }
        return new JSONObject().put("id", id).put("minSdk", minSdk).put("maxSdk", maxSdk).put("apks", apks);
    }

    /** The same content as write_manifest() in distribution/release.py creates. */
    static JSONObject manifest(String version, long versionCode) throws JSONException {
        return new JSONObject()
            .put("schemaVersion", 1)
            .put("applicationId", "com.termux")
            .put("releaseVersion", version)
            .put("tag", "v" + version)
            .put("versionCode", versionCode)
            .put("termuxVersionName", "0.118.0")
            .put("commit", repeat("c", 40))
            .put("signingCertificateSha256", CERTIFICATE)
            .put("variants", new JSONArray()
                .put(variant(version, VARIANT_7, 24, JSONObject.NULL))
                .put(variant(version, VARIANT_5, 21, 23)));
    }

    /** A release without any files, in the format of the GitHub API. */
    static JSONObject sourceOnlyRelease(String version) throws JSONException {
        return new JSONObject().put("tag_name", "v" + version).put("draft", false).put("prerelease", true)
            .put("body", "Notes of " + version).put("assets", new JSONArray());
    }

    static JSONObject release(String version) throws JSONException {
        JSONArray assets = new JSONArray();
        for (String variant : new String[]{VARIANT_7, VARIANT_5}) {
            for (String abi : ABIS)
                assets.put(new JSONObject().put("name", fileName(version, variant, abi)).put("size", APK.length)
                    .put("state", "uploaded"));
        }
        assets.put(new JSONObject().put("name", ReleaseManifest.FILE_NAME).put("size", 1).put("state", "uploaded"));
        return sourceOnlyRelease(version).put("assets", assets);
    }

    /** Valid contents of the arm64 APK for Android 7 of version 0.5.0. */
    static ApkInfo apkInfo() {
        return apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a");
    }

    static ApkInfo apkInfo(String packageName, long versionCode, String versionName, String releaseVersion,
                           String variant, boolean isDebuggable, String signer, String... abis) {
        return new ApkInfo(packageName, versionCode, versionName, releaseVersion, variant, isDebuggable,
            Collections.singleton(signer), new HashSet<>(Arrays.asList(abis)));
    }

    /** A client that offers version 0.5.0 with version code 100002. */
    public static FakeHttpClient clientWithUpdate() throws JSONException {
        FakeHttpClient client = new FakeHttpClient();
        client.setReleases(release("0.5.0"));
        client.addManifest("0.5.0", manifest("0.5.0", 100002));
        client.bodies.put(GitHubReleases.getAssetUrl("v0.5.0", fileName("0.5.0", VARIANT_7, "arm64-v8a")), APK);
        return client;
    }

    public static UpdateManager manager(InstalledApp app, HttpClient client, ApkInspector inspector, File directory,
                                        Executor worker) {
        return manager(app, client, inspector, new FakeHandoff(), directory, worker);
    }

    public static UpdateManager manager(InstalledApp app, HttpClient client, ApkInspector inspector, FakeHandoff handoff,
                                        File directory, Executor worker) {
        return new UpdateManager(app, new GitHubReleases(client), new ApkDownloader(client), inspector, handoff, directory,
            worker, Runnable::run);
    }

    static UpdateManager manager(InstalledApp app, ReleaseSource source, HttpClient client, ApkInspector inspector,
                                 File directory, Executor worker) {
        return new UpdateManager(app, source, new ApkDownloader(client), inspector, new FakeHandoff(), directory, worker,
            Runnable::run);
    }

    /** Reports the version of {@link #installedApp()}, until it is changed like an update does. */
    public static final class FakeHandoff extends InstallHandoff {
        public int installedVersionCode = 100001;

        public FakeHandoff() {
            super(RuntimeEnvironment.getApplication());
        }

        @Override
        Integer getInstalledVersionCode() {
            return installedVersionCode;
        }
    }

    public static final class FakeInspector implements ApkInspector {
        ApkInfo info = apkInfo();

        @Override
        public ApkInfo inspect(File apk) {
            return info;
        }
    }

    /** Runs tasks only when asked to, like a thread that is still busy. */
    public static final class QueueExecutor implements Executor {
        private final Queue<Runnable> mTasks = new ArrayDeque<>();

        @Override
        public void execute(Runnable task) {
            mTasks.add(task);
        }

        public void runAll() {
            Runnable task;
            while ((task = mTasks.poll()) != null) task.run();
        }
    }

    public static final class FakeHttpClient implements HttpClient {
        final Map<String, byte[]> bodies = new HashMap<>();
        final Map<String, String> headers = new HashMap<>();
        final List<String> requests = new ArrayList<>();
        /** Those of {@link #requests} that allow redirects. */
        final List<String> redirectableRequests = new ArrayList<>();
        /** Used for all responses if it is not 200. */
        int status = 200;
        /** Thrown instead of a response. */
        IOException error;
        /** Called before each read of a body. */
        ReadHook readHook = () -> {};

        interface ReadHook {
            void beforeRead() throws IOException;
        }

        void setReleases(JSONObject... releases) {
            bodies.put(GitHubReleases.RELEASES_URL,
                new JSONArray(Arrays.asList(releases)).toString().getBytes(StandardCharsets.UTF_8));
        }

        void addManifest(String version, JSONObject manifest) {
            bodies.put(GitHubReleases.getAssetUrl("v" + version, ReleaseManifest.FILE_NAME),
                manifest.toString().getBytes(StandardCharsets.UTF_8));
        }

        void addText(String url, String text) {
            bodies.put(url, text.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public Response get(String url, String accept, boolean followRedirects) throws IOException {
            requests.add(url);
            if (followRedirects) redirectableRequests.add(url);
            if (error != null) throw error;
            byte[] body = bodies.get(url);
            int responseStatus = status != 200 ? status : body == null ? 404 : 200;
            return new Response() {
                @Override
                public int getStatus() {
                    return responseStatus;
                }

                @Override
                public String getHeader(String name) {
                    return headers.get(name);
                }

                @Override
                public InputStream getBody() {
                    return new FilterInputStream(new ByteArrayInputStream(body)) {
                        @Override
                        public int read(byte[] buffer, int offset, int length) throws IOException {
                            readHook.beforeRead();
                            return super.read(buffer, offset, length);
                        }
                    };
                }

                @Override
                public void close() {}
            };
        }
    }

}
