package com.termux.app.update;

import com.termux.app.update.ReleaseSource.CheckResult;
import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateFixtures.FakeHttpClient;

import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

import static com.termux.app.update.UpdateFixtures.installedApp;
import static com.termux.app.update.UpdateFixtures.manifest;
import static com.termux.app.update.UpdateFixtures.release;
import static com.termux.app.update.UpdateFixtures.sourceOnlyRelease;

/** Checks which release is selected, and the errors of the GitHub API. */
@RunWith(RobolectricTestRunner.class)
public class GitHubReleasesTest {

    private final FakeHttpClient mClient = new FakeHttpClient();

    private CheckResult find() throws UpdateException {
        return new GitHubReleases(mClient).findUpdate(installedApp(), () -> {});
    }

    private UpdateException assertFails(Reason reason) {
        try {
            find();
        } catch (UpdateException e) {
            Assert.assertEquals(reason, e.reason);
            return e;
        }
        throw new AssertionError("Did not fail with " + reason);
    }

    @Test
    public void testPrerelease() throws Exception {
        mClient.setReleases(release("0.5.0"));
        mClient.addManifest("0.5.0", manifest("0.5.0", 100002));

        CheckResult result = find();
        Assert.assertNotNull(result.update);
        Assert.assertTrue(result.update.isPrerelease);
        Assert.assertEquals("0.5.0", result.update.manifest.releaseVersion);
        Assert.assertEquals("arm64-v8a", result.update.apk.abi);
        Assert.assertEquals("Notes of 0.5.0", result.update.notes);
        Assert.assertEquals("https://github.com/fsilverio-dev/omaterm/releases/download/v0.5.0/" +
            "omaterm_0.5.0_android-7-and-newer_arm64-v8a.apk", result.update.apkUrl);
        Assert.assertTrue("GitHub redirects downloads", result.update.followRedirects);
        Assert.assertEquals(mClient.requests, mClient.redirectableRequests);
    }

    @Test
    public void testStableReleaseWithoutNotes() throws Exception {
        mClient.setReleases(release("0.5.0").put("prerelease", false).put("body", JSONObject.NULL));
        mClient.addManifest("0.5.0", manifest("0.5.0", 100002));

        CheckResult result = find();
        Assert.assertNotNull(result.update);
        Assert.assertFalse(result.update.isPrerelease);
        Assert.assertEquals("", result.update.notes);
    }

    @Test
    public void testDraftsAndSourceOnlyReleasesAreIgnored() throws Exception {
        mClient.setReleases(release("0.6.0").put("draft", true), sourceOnlyRelease("0.5.0"));
        mClient.addManifest("0.6.0", manifest("0.6.0", 100003));

        CheckResult result = find();
        Assert.assertNull(result.update);
        Assert.assertEquals(0, result.rejectedReleases);
        Assert.assertEquals("Must not request their manifests", 1, mClient.requests.size());
    }

    /** Neither the order of the releases nor their names decide. */
    @Test
    public void testHighestVersionCodeIsSelected() throws Exception {
        mClient.setReleases(release("0.9.0"), release("0.5.1"), release("0.5.0"));
        mClient.addManifest("0.9.0", manifest("0.9.0", 100002));
        mClient.addManifest("0.5.1", manifest("0.5.1", 100004));
        mClient.addManifest("0.5.0", manifest("0.5.0", 100003));

        CheckResult result = find();
        Assert.assertNotNull(result.update);
        Assert.assertEquals("0.5.1", result.update.manifest.releaseVersion);
    }

    @Test
    public void testVersionCodeMustBeHigher() throws Exception {
        // The same code as the installed one, with a higher version name.
        mClient.setReleases(release("9.0.0"));
        mClient.addManifest("9.0.0", manifest("9.0.0", 100001));
        Assert.assertNull(find().update);
    }

    @Test
    public void testRejectedReleaseDoesNotHideOthers() throws Exception {
        mClient.setReleases(release("0.7.0"), release("0.6.0"), release("0.5.0"));
        mClient.addManifest("0.7.0", manifest("0.7.0", 100004).put("schemaVersion", 2));
        mClient.addManifest("0.6.0", manifest("0.5.9", 100003)); // For another tag
        mClient.addManifest("0.5.0", manifest("0.5.0", 100002));

        CheckResult result = find();
        Assert.assertNotNull(result.update);
        Assert.assertEquals("0.5.0", result.update.manifest.releaseVersion);
        Assert.assertEquals(2, result.rejectedReleases);
    }

    @Test
    public void testMissingApkFile() throws Exception {
        JSONObject release = release("0.5.0");
        release.getJSONArray("assets").remove(0); // arm64-v8a for Android 7
        mClient.setReleases(release);
        mClient.addManifest("0.5.0", manifest("0.5.0", 100002));

        CheckResult result = find();
        Assert.assertNull(result.update);
        Assert.assertEquals(1, result.rejectedReleases);
    }

    @Test
    public void testNetworkErrors() {
        mClient.error = new UnknownHostException();
        assertFails(Reason.OFFLINE);
        mClient.error = new SocketTimeoutException();
        assertFails(Reason.TIMEOUT);
        mClient.error = new IOException();
        assertFails(Reason.NETWORK);
    }

    @Test
    public void testServerErrors() {
        mClient.status = 500;
        assertFails(Reason.SERVER);
        mClient.status = 403;
        assertFails(Reason.SERVER);
    }

    @Test
    public void testRateLimit() {
        mClient.status = 403;
        mClient.headers.put("X-RateLimit-Remaining", "0");
        mClient.headers.put("X-RateLimit-Reset", "1800000000");
        Assert.assertEquals(1800000000000L, assertFails(Reason.RATE_LIMITED).retryAtMillis);

        mClient.headers.clear();
        mClient.status = 429;
        Assert.assertEquals(0, assertFails(Reason.RATE_LIMITED).retryAtMillis);

        mClient.headers.put("Retry-After", "60");
        Assert.assertTrue(assertFails(Reason.RATE_LIMITED).retryAtMillis > System.currentTimeMillis());
    }

    @Test
    public void testInvalidResponse() {
        for (String body : new String[]{"", "{}", "[1]", "[{}]"}) {
            mClient.bodies.put(GitHubReleases.RELEASES_URL, body.getBytes(StandardCharsets.UTF_8));
            assertFails(Reason.INVALID_RESPONSE);
        }
    }

    /** A manifest that cannot be downloaded must not look like there is no update. */
    @Test
    public void testManifestRequestFails() throws Exception {
        mClient.setReleases(release("0.5.0"));
        assertFails(Reason.SERVER);
    }

    @Test
    public void testOnlyHttpsIsRequested() {
        for (String url : new String[]{"http://github.com/", "file:///etc/hosts"}) {
            try {
                new UrlConnectionHttpClient().get(url, "*/*", true);
            } catch (IOException e) {
                Assert.assertTrue(e.getMessage(), e.getMessage().contains("Not an HTTPS URL"));
                continue;
            }
            Assert.fail(url);
        }
    }

}
