package com.termux.app.update;

import com.termux.app.update.ReleaseSource.CheckResult;
import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateFixtures.FakeHttpClient;
import com.termux.app.update.UpdateFixtures.FakeInspector;
import com.termux.app.update.UpdateFixtures.QueueExecutor;
import com.termux.app.update.UpdateState.Phase;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.net.UnknownHostException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

import static com.termux.app.update.UpdateFixtures.APK;
import static com.termux.app.update.UpdateFixtures.CERTIFICATE;
import static com.termux.app.update.UpdateFixtures.VARIANT_5;
import static com.termux.app.update.UpdateFixtures.VARIANT_7;
import static com.termux.app.update.UpdateFixtures.fileName;
import static com.termux.app.update.UpdateFixtures.installedApp;
import static com.termux.app.update.UpdateFixtures.manifest;

/** Checks the discovery of releases on a private server, and that only its own files are requested. */
@RunWith(RobolectricTestRunner.class)
public class PrivateReleasesTest {

    private static final String SERVER = "https://updates.example.com/omaterm/";
    private static final String INDEX_URL = SERVER + "latest.json";
    private static final String MANIFEST_PATH = "v0.5.0/omaterm-release-manifest.json";

    @Rule
    public final TemporaryFolder mFolder = new TemporaryFolder();

    private final FakeHttpClient mClient = new FakeHttpClient();

    @Before
    public void setUp() throws Exception {
        setIndex(MANIFEST_PATH);
        setManifest(android7Manifest("0.5.0", 100002));
    }

    /** Like {@code release.py private} creates it. */
    private static JSONObject android7Manifest(String version, long versionCode) throws JSONException {
        JSONObject manifest = manifest(version, versionCode);
        manifest.getJSONArray("variants").remove(1);
        return manifest;
    }

    private void setIndex(Object manifestPath) throws JSONException {
        mClient.addText(INDEX_URL, new JSONObject().put("schemaVersion", 1).put("manifest", manifestPath).toString());
    }

    private void setManifest(JSONObject manifest) {
        mClient.addText(SERVER + MANIFEST_PATH, manifest.toString());
    }

    private PrivateReleases source() {
        HttpsUrl server = HttpsUrl.parse(SERVER);
        Assert.assertNotNull(server);
        return new PrivateReleases(mClient, server);
    }

    private CheckResult find(InstalledApp app) throws UpdateException {
        return source().findUpdate(app, () -> {});
    }

    private void assertFails(Reason reason) {
        try {
            find(installedApp());
        } catch (UpdateException e) {
            Assert.assertEquals(e.getMessage(), reason, e.reason);
            return;
        }
        Assert.fail("Did not fail with " + reason);
    }

    @Test
    public void testDiscovery() throws Exception {
        CheckResult result = find(installedApp());
        Assert.assertNotNull(result.update);
        Assert.assertEquals("0.5.0", result.update.manifest.releaseVersion);
        Assert.assertEquals(SERVER + "v0.5.0/" + fileName("0.5.0", VARIANT_7, "arm64-v8a"), result.update.apkUrl);
        Assert.assertFalse(result.update.followRedirects);
        Assert.assertEquals(Arrays.asList(INDEX_URL, SERVER + MANIFEST_PATH), mClient.requests);
        Assert.assertEquals(Collections.emptyList(), mClient.redirectableRequests);
    }

    @Test
    public void testCompatibleApk() throws Exception {
        for (String abi : new String[]{"arm64-v8a", "armeabi-v7a", "x86_64", "x86"}) {
            CheckResult result = find(installedApp(VARIANT_7, abi, true, 34, CERTIFICATE));
            Assert.assertNotNull(abi, result.update);
            Assert.assertEquals(fileName("0.5.0", VARIANT_7, abi), result.update.apk.file);
        }
        Assert.assertNull("Not in the manifest", find(installedApp(VARIANT_5, "arm64-v8a", true, 23, CERTIFICATE)).update);
        Assert.assertNull("Not for this Android version",
            find(installedApp(VARIANT_7, "arm64-v8a", true, 23, CERTIFICATE)).update);
    }

    @Test
    public void testSameAndOlderVersion() throws Exception {
        // Installed: 100002 and 100003.
        for (long installed : new long[]{100002, 100003}) {
            InstalledApp app = new InstalledApp("com.termux", installed, "0.4.0", VARIANT_7, "arm64-v8a", true, 34,
                Collections.singleton(CERTIFICATE), CERTIFICATE);
            Assert.assertNull(find(app).update);
        }
    }

    @Test
    public void testMissingFiles() {
        mClient.bodies.remove(SERVER + MANIFEST_PATH);
        assertFails(Reason.SERVER);
        mClient.bodies.remove(INDEX_URL);
        assertFails(Reason.MISSING_INDEX);
    }

    @Test
    public void testMalformedIndex() {
        String valid = "{\"schemaVersion\": 1, \"manifest\": \"" + MANIFEST_PATH + "\"}";
        for (String index : new String[]{"", "{", "[]", "null", "{}", "<html></html>", valid + "{}",
            "{\"schemaVersion\": 1}", "{\"manifest\": \"" + MANIFEST_PATH + "\"}",
            valid.replace("1,", "2,"), valid.replace("1,", "\"1\","),
            "{\"schemaVersion\": 1, \"manifest\": null}", "{\"schemaVersion\": 1, \"manifest\": 5}"}) {
            mClient.addText(INDEX_URL, index);
            assertFails(Reason.INVALID_INDEX);
        }
        mClient.addText(INDEX_URL, UpdateFixtures.repeat(" ", 20000));
        assertFails(Reason.INVALID_RESPONSE);
    }

    @Test
    public void testInvalidManifest() throws Exception {
        setManifest(android7Manifest("0.5.0", 100002).put("schemaVersion", 2));
        assertFails(Reason.INVALID_MANIFEST);
        setManifest(android7Manifest("0.5.0", 100002).put("signingCertificateSha256", UpdateFixtures.OTHER_CERTIFICATE));
        assertFails(Reason.INVALID_MANIFEST);
        // In the directory of another version.
        setManifest(android7Manifest("0.6.0", 100003));
        assertFails(Reason.INVALID_MANIFEST);
    }

    @Test
    public void testOtherOriginsAreNotRequested() throws Exception {
        for (String url : new String[]{
            "https://evil.example.com/" + MANIFEST_PATH, "//evil.example.com/" + MANIFEST_PATH,
            "http://updates.example.com/omaterm/" + MANIFEST_PATH,
            "https://updates.example.com:8443/omaterm/" + MANIFEST_PATH,
            "https://updates.example.com@evil.example.com/" + MANIFEST_PATH,
            "https://user:password@updates.example.com/omaterm/" + MANIFEST_PATH,
            "file:///" + MANIFEST_PATH, "../../../" + MANIFEST_PATH, "%2e%2e/" + MANIFEST_PATH,
            MANIFEST_PATH + "?token=1", MANIFEST_PATH + "#1", "a b/" + MANIFEST_PATH}) {
            mClient.requests.clear();
            setIndex(url);
            assertFails(Reason.INVALID_INDEX);
            Assert.assertEquals(url, Collections.singletonList(INDEX_URL), mClient.requests);
        }
    }

    @Test
    public void testAbsoluteUrlWithSameOrigin() throws Exception {
        setIndex("https://UPDATES.example.com:443/omaterm/" + MANIFEST_PATH);
        Assert.assertNotNull(find(installedApp()).update);
    }

    @Test
    public void testApkPathCannotLeaveTheRelease() throws Exception {
        for (String file : new String[]{"https://evil.example.com/a.apk", "../a.apk", "/a.apk"}) {
            JSONObject manifest = android7Manifest("0.5.0", 100002);
            manifest.getJSONArray("variants").getJSONObject(0).getJSONArray("apks").getJSONObject(0).put("file", file);
            setManifest(manifest);
            assertFails(Reason.INVALID_MANIFEST);
        }
    }

    @Test
    public void testRedirectsAndNetworkErrors() {
        mClient.status = 302;
        assertFails(Reason.SERVER);
        mClient.error = new UnknownHostException();
        assertFails(Reason.OFFLINE);
    }

    @Test
    public void testServerUrls() {
        String[][] valid = {
            {"https://example.com", "https://example.com/"}, {"HTTPS://Example.COM:443/", "https://example.com/"},
            {"https://example.com:8443/a/b", "https://example.com:8443/a/b"}, {"https://[::1]/", "https://[::1]/"}
        };
        for (String[] url : valid) Assert.assertEquals(url[1], String.valueOf(HttpsUrl.parse(url[0])));

        for (String url : new String[]{"", "example.com", "http://example.com/", "ftp://example.com/", "https://",
            "https:///path", "https:example.com", "https://user@example.com/", "https://user:password@example.com/",
            "https://example.com/?a=b", "https://example.com/#a", "https://example.com:0/", "https://example.com:70000/",
            "https://example.com/../a", "https://example.com/a//b", "https://example.com/%2e", "https://exa mple.com/",
            "https://example.com\\a"}) Assert.assertNull(url, HttpsUrl.parse(url));
    }

    /** The same state machine, download and verification as for GitHub. */
    @Test
    public void testDownload() throws Exception {
        mClient.bodies.put(SERVER + "v0.5.0/" + fileName("0.5.0", VARIANT_7, "arm64-v8a"), APK);
        QueueExecutor worker = new QueueExecutor();
        UpdateManager manager = UpdateFixtures.manager(installedApp(), source(), mClient, new FakeInspector(),
            mFolder.getRoot(), worker);
        manager.check();
        worker.runAll();
        manager.download();
        worker.runAll();

        Assert.assertEquals(Phase.READY, manager.getState().phase);
        Assert.assertArrayEquals(APK, Files.readAllBytes(manager.getApkFile().toPath()));
        Assert.assertEquals(Collections.emptyList(), mClient.redirectableRequests);
    }

}
