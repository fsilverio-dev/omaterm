package com.termux.app.update;

import android.content.pm.PackageInfo;
import android.content.pm.Signature;

import com.termux.app.update.ApkInspector.ApkInfo;
import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateFixtures.FakeInspector;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.termux.app.update.UpdateFixtures.APK;
import static com.termux.app.update.UpdateFixtures.CERTIFICATE;
import static com.termux.app.update.UpdateFixtures.OTHER_CERTIFICATE;
import static com.termux.app.update.UpdateFixtures.VARIANT_5;
import static com.termux.app.update.UpdateFixtures.VARIANT_7;
import static com.termux.app.update.UpdateFixtures.apkInfo;
import static com.termux.app.update.UpdateFixtures.installedApp;
import static com.termux.app.update.UpdateFixtures.manifest;

/** Checks that an APK is rejected if anything differs from its release or from the installed app. */
@RunWith(RobolectricTestRunner.class)
public class ApkVerifierTest {

    @Rule
    public final TemporaryFolder mFolder = new TemporaryFolder();

    private final FakeInspector mInspector = new FakeInspector();
    private InstalledApp mApp = installedApp();
    private AvailableUpdate mUpdate;
    private File mApk;

    @Before
    public void setUp() throws Exception {
        ReleaseManifest manifest = ReleaseManifest.parse(manifest("0.5.0", 100002).toString(), CERTIFICATE);
        ReleaseManifest.Apk apk = manifest.select(mApp);
        Assert.assertNotNull(apk);
        mUpdate = new AvailableUpdate(manifest, apk, GitHubReleases.getAssetUrl(manifest.tag, apk.file), true, "", true);
        mApk = mFolder.newFile("test.apk");
        Files.write(mApk.toPath(), APK);
    }

    private void verify() throws UpdateException {
        ApkVerifier.verify(mApk, mUpdate, mApp, mInspector);
    }

    private void assertRejected(Reason reason) {
        try {
            verify();
        } catch (UpdateException e) {
            Assert.assertEquals(e.getMessage(), reason, e.reason);
            return;
        }
        Assert.fail("Accepted instead of " + reason);
    }

    private void assertRejected(Reason reason, ApkInfo info) {
        mInspector.info = info;
        assertRejected(reason);
    }

    @Test
    public void testValid() throws Exception {
        verify();
    }

    @Test
    public void testSizeMismatch() throws Exception {
        Files.write(mApk.toPath(), Arrays.copyOf(APK, APK.length - 1));
        assertRejected(Reason.SIZE_MISMATCH);
    }

    @Test
    public void testChecksumMismatch() throws Exception {
        byte[] changed = APK.clone();
        changed[100]++;
        Files.write(mApk.toPath(), changed);
        assertRejected(Reason.CHECKSUM_MISMATCH);
    }

    @Test
    public void testNotParsable() {
        assertRejected(Reason.INVALID_APK, null);
    }

    @Test
    public void testPackageMismatch() {
        assertRejected(Reason.PACKAGE_MISMATCH,
            apkInfo("com.example", 100002, "0.118.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a"));
    }

    /** The manifest has the right certificate, but the APK does not. */
    @Test
    public void testCertificateMismatch() {
        assertRejected(Reason.CERTIFICATE_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7, false, OTHER_CERTIFICATE, "arm64-v8a"));
        assertRejected(Reason.CERTIFICATE_MISMATCH, new ApkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7,
            false, Collections.emptySet(), Collections.singleton("arm64-v8a")));
        assertRejected(Reason.CERTIFICATE_MISMATCH, new ApkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7,
            false, new HashSet<>(Arrays.asList(CERTIFICATE, OTHER_CERTIFICATE)), Collections.singleton("arm64-v8a")));
    }

    @Test
    public void testInstalledCertificateMismatch() {
        // Matches the pinned one, but not the installed app.
        mApp = installedApp(VARIANT_7, "arm64-v8a", true, 34, OTHER_CERTIFICATE);
        assertRejected(Reason.CERTIFICATE_MISMATCH);

        // Matches the installed app, but not the pinned one.
        assertRejected(Reason.CERTIFICATE_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7, false, OTHER_CERTIFICATE, "arm64-v8a"));
    }

    @Test
    public void testVersionCode() {
        for (long versionCode : new long[]{100001, 118})
            assertRejected(Reason.NOT_NEWER,
                apkInfo("com.termux", versionCode, "0.118.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a"));
        // Newer, but not what the manifest claims.
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100003, "0.118.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a"));
    }

    @Test
    public void testMetadataMismatch() {
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100002, "0.119.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a"));
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", "0.6.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a"));
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", null, VARIANT_7, false, CERTIFICATE, "arm64-v8a"));
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7, true, CERTIFICATE, "arm64-v8a"));
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "x86"));
        assertRejected(Reason.METADATA_MISMATCH,
            apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_7, false, CERTIFICATE, "arm64-v8a", "x86"));
    }

    @Test
    public void testVariantMismatch() {
        for (String variant : new String[]{VARIANT_5, null})
            assertRejected(Reason.VARIANT_MISMATCH,
                apkInfo("com.termux", 100002, "0.118.0", "0.5.0", variant, false, CERTIFICATE, "arm64-v8a"));
    }

    @Test
    public void testReadAbis() throws Exception {
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(mApk))) {
            for (String name : new String[]{"AndroidManifest.xml", "lib/x86/libtermux.so", "lib/x86/libtermux-bootstrap.so",
                "lib/arm64-v8a/libtermux.so", "assets/lib/mips/file", "lib/file"}) {
                zip.putNextEntry(new ZipEntry(name));
                zip.closeEntry();
            }
        }
        Assert.assertEquals(new HashSet<>(Arrays.asList("x86", "arm64-v8a")), AndroidApkInspector.readAbis(mApk));
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testSignerDigest() {
        PackageInfo info = new PackageInfo();
        Assert.assertEquals(Collections.emptySet(), AndroidApkInspector.getSigners(info));

        info.signatures = new Signature[]{new Signature(new byte[]{'a', 'b', 'c'})};
        Assert.assertEquals(Collections.singleton("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),
            AndroidApkInspector.getSigners(info));
    }

}
