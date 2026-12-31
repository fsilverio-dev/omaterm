package com.termux.app.update;

import com.termux.BuildConfig;
import com.termux.app.update.UpdateException.Reason;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static com.termux.app.update.UpdateFixtures.CERTIFICATE;
import static com.termux.app.update.UpdateFixtures.OTHER_CERTIFICATE;
import static com.termux.app.update.UpdateFixtures.VARIANT_5;
import static com.termux.app.update.UpdateFixtures.VARIANT_7;
import static com.termux.app.update.UpdateFixtures.fileName;
import static com.termux.app.update.UpdateFixtures.installedApp;
import static com.termux.app.update.UpdateFixtures.manifest;
import static com.termux.app.update.UpdateFixtures.repeat;

/** Checks the parsing of release manifests, and the selection of the APK for the device. */
@RunWith(RobolectricTestRunner.class)
public class ReleaseManifestTest {

    private static void assertRejected(String json) {
        try {
            ReleaseManifest.parse(json, CERTIFICATE);
        } catch (UpdateException e) {
            Assert.assertEquals(Reason.INVALID_MANIFEST, e.reason);
            return;
        }
        Assert.fail("Accepted: " + json);
    }

    private static JSONObject firstVariant(JSONObject manifest) throws Exception {
        return manifest.getJSONArray("variants").getJSONObject(0);
    }

    private static JSONObject firstApk(JSONObject manifest) throws Exception {
        return firstVariant(manifest).getJSONArray("apks").getJSONObject(0);
    }

    @Test
    public void testValid() throws Exception {
        ReleaseManifest manifest = ReleaseManifest.parse(manifest("0.5.0", 100002).toString(2) + "\n", CERTIFICATE);
        Assert.assertEquals("0.5.0", manifest.releaseVersion);
        Assert.assertEquals("v0.5.0", manifest.tag);
        Assert.assertEquals(100002, manifest.versionCode);
        Assert.assertEquals("0.118.0", manifest.termuxVersionName);
    }

    @Test
    public void testMalformed() throws Exception {
        String valid = manifest("0.5.0", 100002).toString();
        for (String json : new String[]{"", "{", "{}", "[]", "null", "\"text\"", valid + "{}",
            valid.substring(0, valid.length() - 1)}) assertRejected(json);
    }

    @Test
    public void testUnsupportedSchema() throws Exception {
        for (Object version : new Object[]{0, 2, "1", 1.5, true, JSONObject.NULL})
            assertRejected(manifest("0.5.0", 100002).put("schemaVersion", version).toString());
    }

    @Test
    public void testMissingFields() throws Exception {
        for (String field : new String[]{"schemaVersion", "applicationId", "releaseVersion", "tag", "versionCode",
            "termuxVersionName", "commit", "signingCertificateSha256", "variants"}) {
            JSONObject manifest = manifest("0.5.0", 100002);
            manifest.remove(field);
            assertRejected(manifest.toString());
        }
        for (String field : new String[]{"id", "minSdk", "maxSdk", "apks"}) {
            JSONObject manifest = manifest("0.5.0", 100002);
            firstVariant(manifest).remove(field);
            assertRejected(manifest.toString());
        }
        for (String field : new String[]{"abi", "file", "size", "sha256"}) {
            JSONObject manifest = manifest("0.5.0", 100002);
            firstApk(manifest).remove(field);
            assertRejected(manifest.toString());
        }
    }

    @Test
    public void testInvalidValues() throws Exception {
        Object[][] fields = {
            {"applicationId", "com.example"}, {"releaseVersion", "latest"}, {"tag", "v0.6.0"}, {"versionCode", 118},
            {"versionCode", "100002"}, {"versionCode", 2100000001L}, {"commit", "main"},
            {"signingCertificateSha256", OTHER_CERTIFICATE}, {"signingCertificateSha256", ""},
            {"variants", new JSONArray()}
        };
        for (Object[] field : fields)
            assertRejected(manifest("0.5.0", 100002).put((String) field[0], field[1]).toString());

        Object[][] apkFields = {
            {"abi", "mips"}, {"abi", "x86"}, {"file", "../evil.apk"}, {"file", "a/b.apk"}, {"file", "app.zip"},
            {"size", 0}, {"size", -1}, {"size", "10"}, {"size", 5000000000L}, {"sha256", "abc"},
            {"sha256", repeat("AB", 32)}
        };
        for (Object[] field : apkFields) {
            JSONObject manifest = manifest("0.5.0", 100002);
            firstApk(manifest).put((String) field[0], field[1]);
            assertRejected(manifest.toString());
        }

        JSONObject duplicate = manifest("0.5.0", 100002);
        firstVariant(duplicate).put("id", VARIANT_5);
        assertRejected(duplicate.toString());
    }

    /** A build without a pinned certificate must not accept anything. */
    @Test(expected = UpdateException.class)
    public void testNoPinnedCertificate() throws Exception {
        ReleaseManifest.parse(manifest("0.5.0", 100002).toString(), "");
    }

    /** It is read from the file that the release tooling uses. */
    @Test
    public void testPinnedCertificateIsSet() {
        Assert.assertTrue(BuildConfig.OMATERM_SIGNING_CERTIFICATE_SHA256,
            BuildConfig.OMATERM_SIGNING_CERTIFICATE_SHA256.matches("[0-9a-f]{64}"));
    }

    private static String select(JSONObject manifest, InstalledApp app) throws Exception {
        ReleaseManifest.Apk apk = ReleaseManifest.parse(manifest.toString(), CERTIFICATE).select(app);
        return apk == null ? null : apk.file;
    }

    private static String select(JSONObject manifest, String variant, String abi, boolean isAbiPreferred, int sdk) throws Exception {
        return select(manifest, installedApp(variant, abi, isAbiPreferred, sdk, CERTIFICATE));
    }

    @Test
    public void testSelectKeepsVariantAndAbi() throws Exception {
        JSONObject manifest = manifest("0.5.0", 100002);
        for (String abi : new String[]{"arm64-v8a", "armeabi-v7a", "x86_64", "x86"}) {
            Assert.assertEquals(fileName("0.5.0", VARIANT_7, abi), select(manifest, VARIANT_7, abi, true, 34));
            Assert.assertEquals(fileName("0.5.0", VARIANT_5, abi), select(manifest, VARIANT_5, abi, true, 22));
        }
        // A 32-bit installation on a 64-bit device has 32-bit packages.
        Assert.assertEquals(fileName("0.5.0", VARIANT_7, "armeabi-v7a"),
            select(manifest, VARIANT_7, "armeabi-v7a", false, 34));
    }

    @Test
    public void testSelectRequiresSupportedVariant() throws Exception {
        JSONObject manifest = manifest("0.5.0", 100002);
        Assert.assertNull("Must not switch to the other variant", select(manifest, VARIANT_5, "arm64-v8a", true, 34));
        Assert.assertNull(select(manifest, VARIANT_7, "arm64-v8a", true, 23));
        Assert.assertNull(select(manifest, "apt-android-9", "arm64-v8a", true, 34));

        manifest.getJSONArray("variants").remove(0);
        Assert.assertNull(select(manifest, VARIANT_7, "arm64-v8a", true, 34));
    }

    @Test
    public void testSelectFallsBackToUniversal() throws Exception {
        JSONObject manifest = manifest("0.5.0", 100002);
        JSONArray apks = firstVariant(manifest).getJSONArray("apks");
        apks.remove(1); // armeabi-v7a
        apks.remove(0); // arm64-v8a
        Assert.assertEquals(fileName("0.5.0", VARIANT_7, "universal"), select(manifest, VARIANT_7, "arm64-v8a", true, 34));
        Assert.assertNull("Android would install another ABI", select(manifest, VARIANT_7, "armeabi-v7a", false, 34));
        Assert.assertNull("Not in the universal APK", select(manifest, VARIANT_7, "riscv64", true, 34));
    }

    @Test
    public void testInstalledAbi() {
        Assert.assertEquals("arm64-v8a", InstalledApp.getAbi("/data/app/com.termux-1/lib/arm64"));
        Assert.assertEquals("armeabi-v7a", InstalledApp.getAbi("/data/app/com.termux-1/lib/arm"));
        Assert.assertEquals("x86_64", InstalledApp.getAbi("/data/app/com.termux-1/lib/x86_64"));
        Assert.assertEquals("x86", InstalledApp.getAbi("/data/app/com.termux-1/lib/x86"));
        Assert.assertNull(InstalledApp.getAbi("/system/lib"));
        Assert.assertNull(InstalledApp.getAbi(null));
    }

}
