package com.termux.app.update;

import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateFixtures.FakeHandoff;
import com.termux.app.update.UpdateFixtures.FakeHttpClient;
import com.termux.app.update.UpdateFixtures.FakeInspector;
import com.termux.app.update.UpdateFixtures.QueueExecutor;
import com.termux.app.update.UpdateState.Phase;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.termux.app.update.UpdateFixtures.APK;
import static com.termux.app.update.UpdateFixtures.OTHER_CERTIFICATE;
import static com.termux.app.update.UpdateFixtures.VARIANT_5;
import static com.termux.app.update.UpdateFixtures.VARIANT_7;
import static com.termux.app.update.UpdateFixtures.apkInfo;
import static com.termux.app.update.UpdateFixtures.installedApp;

/** Checks the states of the updater, and that only a complete and verified APK is kept. */
@RunWith(RobolectricTestRunner.class)
public class UpdateManagerTest {

    @Rule
    public final TemporaryFolder mFolder = new TemporaryFolder();

    private final FakeInspector mInspector = new FakeInspector();
    private final QueueExecutor mWorker = new QueueExecutor();
    private final FakeHandoff mHandoff = new FakeHandoff();
    private FakeHttpClient mClient;
    private File mDirectory;
    private UpdateManager mManager;

    @Before
    public void setUp() throws Exception {
        mClient = UpdateFixtures.clientWithUpdate();
        mDirectory = new File(mFolder.getRoot(), "updates");
        mManager = createManager(installedApp());
    }

    private UpdateManager createManager(InstalledApp app) {
        UpdateManager manager = UpdateFixtures.manager(app, mClient, mInspector, mHandoff, mDirectory, mWorker);
        mWorker.runAll();
        return manager;
    }

    private void assertState(Phase phase, Reason error) {
        UpdateState state = mManager.getState();
        Assert.assertEquals(phase, state.phase);
        Assert.assertEquals(error, state.error == null ? null : state.error.reason);
    }

    private void assertFiles(String... names) {
        String[] files = mDirectory.list();
        Assert.assertEquals(Arrays.asList(names), files == null ? new ArrayList<>() : Arrays.asList(files));
    }

    private void check() {
        mManager.check();
        mWorker.runAll();
    }

    private void download() {
        mManager.download();
        mWorker.runAll();
    }

    @Test
    public void testNothingIsRequestedWithoutTheUser() {
        assertState(Phase.IDLE, null);
        Assert.assertEquals(0, mClient.requests.size());
    }

    @Test
    public void testCheckAndDownload() throws Exception {
        List<Phase> phases = new ArrayList<>();
        mManager.addListener(state -> {
            if (phases.isEmpty() || phases.get(phases.size() - 1) != state.phase) phases.add(state.phase);
        });
        check();
        download();

        Assert.assertEquals(Arrays.asList(Phase.CHECKING, Phase.AVAILABLE, Phase.DOWNLOADING, Phase.VERIFYING, Phase.READY), phases);
        assertState(Phase.READY, null);
        assertFiles(UpdateManager.APK_NAME);
        Assert.assertArrayEquals(APK, Files.readAllBytes(mManager.getApkFile().toPath()));
    }

    @Test
    public void testFailedCheckCanBeRetried() {
        mClient.error = new IOException();
        check();
        assertState(Phase.IDLE, Reason.NETWORK);

        mClient.error = null;
        check();
        assertState(Phase.AVAILABLE, null);
    }

    @Test
    public void testFailedCheckKeepsKnownUpdate() {
        check();
        mClient.error = new IOException();
        check();
        assertState(Phase.AVAILABLE, Reason.NETWORK);
        Assert.assertNotNull(mManager.getState().update);
    }

    @Test
    public void testSecondActionIsIgnoredWhileBusy() {
        mManager.check();
        mManager.check();
        mManager.download();
        mWorker.runAll();
        Assert.assertEquals("The list of releases and one manifest", 2, mClient.requests.size());
        assertState(Phase.AVAILABLE, null);
    }

    @Test
    public void testCancelCheck() {
        mManager.check();
        mManager.cancel();
        assertState(Phase.IDLE, null);
        mWorker.runAll();
        assertState(Phase.IDLE, null);
        Assert.assertEquals(0, mClient.requests.size());
    }

    @Test
    public void testCancelDownload() {
        check();
        int[] reads = {0};
        mClient.readHook = () -> {
            if (++reads[0] == 2) mManager.cancel();
        };
        download();

        Assert.assertEquals("Must stop reading", 2, reads[0]);
        assertState(Phase.AVAILABLE, null);
        assertFiles();

        mClient.readHook = () -> {};
        download();
        assertState(Phase.READY, null);
    }

    /** Results of the previous source must not be shown, downloaded or installed after changing it. */
    @Test
    public void testSourceChangeForgetsResults() {
        mManager.check();
        mManager.onSourceChanged();
        mWorker.runAll();
        assertState(Phase.IDLE, null);

        check();
        mManager.onSourceChanged();
        assertState(Phase.IDLE, null);
        Assert.assertNull(mManager.getState().update);

        check();
        mManager.download();
        mManager.onSourceChanged();
        mWorker.runAll();
        assertState(Phase.IDLE, null);
        assertFiles();
    }

    /** The cancelled job must not change the state of the next one. */
    @Test
    public void testRestartWhileCancelledJobIsRunning() {
        check();
        mManager.download();
        mManager.cancel();
        mManager.download();
        assertState(Phase.DOWNLOADING, null);
        mWorker.runAll();
        assertState(Phase.READY, null);
        assertFiles(UpdateManager.APK_NAME);
    }

    @Test
    public void testInterruptedDownload() {
        check();
        int[] reads = {0};
        mClient.readHook = () -> {
            if (++reads[0] == 3) throw new IOException("Connection lost");
        };
        download();
        assertState(Phase.AVAILABLE, Reason.NETWORK);
        assertFiles();
    }

    @Test
    public void testWrongSizeAndChecksum() {
        String url = GitHubReleases.getAssetUrl("v0.5.0", UpdateFixtures.fileName("0.5.0", VARIANT_7, "arm64-v8a"));
        check();

        mClient.bodies.put(url, Arrays.copyOf(APK, APK.length - 1));
        download();
        assertState(Phase.AVAILABLE, Reason.SIZE_MISMATCH);
        assertFiles();

        mClient.bodies.put(url, Arrays.copyOf(APK, APK.length + 1));
        download();
        assertState(Phase.AVAILABLE, Reason.SIZE_MISMATCH);
        assertFiles();

        byte[] changed = APK.clone();
        changed[0]++;
        mClient.bodies.put(url, changed);
        download();
        assertState(Phase.AVAILABLE, Reason.CHECKSUM_MISMATCH);
        assertFiles();
    }

    @Test
    public void testContentLengthMismatch() {
        check();
        mClient.headers.put("Content-Length", "1");
        download();
        assertState(Phase.AVAILABLE, Reason.SIZE_MISMATCH);
        assertFiles();
    }

    @Test
    public void testRejectedApkIsDeleted() {
        check();
        mInspector.info = apkInfo("com.termux", 100002, "0.118.0", "0.5.0", VARIANT_5, false,
            UpdateFixtures.CERTIFICATE, "arm64-v8a");
        download();
        assertState(Phase.AVAILABLE, Reason.VARIANT_MISMATCH);
        assertFiles();
    }

    /** Like a debug build with the public test key. */
    @Test
    public void testOtherInstalledCertificate() {
        mManager = createManager(installedApp(VARIANT_7, "arm64-v8a", true, 34, OTHER_CERTIFICATE));
        check();
        int requests = mClient.requests.size();
        download();
        assertState(Phase.AVAILABLE, Reason.INSTALLED_CERTIFICATE);
        Assert.assertEquals("Must not download", requests, mClient.requests.size());
    }

    @Test
    public void testLeftoverFiles() throws Exception {
        Assert.assertTrue(mDirectory.mkdirs());
        Files.write(new File(mDirectory, "partial.apk").toPath(), new byte[10]);
        Files.write(mManager.getApkFile().toPath(), APK);

        // Like after a restart of the process.
        mManager = createManager(installedApp());
        assertFiles(UpdateManager.APK_NAME);

        check();
        int requests = mClient.requests.size();
        download();
        assertState(Phase.READY, null);
        Assert.assertEquals("A valid APK is used again", requests, mClient.requests.size());
    }

    @Test
    public void testApkIsDeletedWhenUpToDate() throws Exception {
        check();
        download();
        mClient.setReleases();
        check();
        assertState(Phase.UP_TO_DATE, null);
        assertFiles();
    }

    @Test
    public void testInstall() {
        mManager.requestInstall();
        assertState(Phase.IDLE, null);

        check();
        download();
        mManager.requestInstall();
        assertState(Phase.VERIFYING, null);
        mWorker.runAll();
        assertState(Phase.INSTALL, null);

        Assert.assertTrue(mManager.consumeInstallRequest());
        Assert.assertFalse("Only once", mManager.consumeInstallRequest());
        assertState(Phase.READY, null);

        mManager.onNotInstalled(Reason.INSTALL_CANCELLED, "test");
        assertState(Phase.READY, Reason.INSTALL_CANCELLED);
        assertFiles(UpdateManager.APK_NAME);
    }

    private void openInstaller() {
        check();
        download();
        mManager.requestInstall();
        mWorker.runAll();
        Assert.assertTrue(mManager.consumeInstallRequest());
    }

    @Test
    public void testNothingToReconcile() {
        Assert.assertFalse(mManager.reconcileInstall());
        assertState(Phase.IDLE, null);

        check();
        download();
        Assert.assertFalse(mManager.reconcileInstall());
        assertState(Phase.READY, null);
    }

    /** The installer was left without a result, like when it stalls. */
    @Test
    public void testIncompleteInstallCanBeRetried() {
        openInstaller();
        Assert.assertFalse(mManager.reconcileInstall());
        assertState(Phase.READY, Reason.INSTALL_INCOMPLETE);
        assertFiles(UpdateManager.APK_NAME);

        // Still verified again before the installer is opened again.
        mManager.requestInstall();
        assertState(Phase.VERIFYING, null);
        mWorker.runAll();
        assertState(Phase.INSTALL, null);
        Assert.assertFalse("Not opened yet", mManager.reconcileInstall());
        Assert.assertTrue(mManager.consumeInstallRequest());
    }

    @Test
    public void testCancelledInstallIsNotReportedAgain() {
        openInstaller();
        mManager.onNotInstalled(Reason.INSTALL_CANCELLED, "test");
        Assert.assertFalse(mManager.reconcileInstall());
        assertState(Phase.READY, Reason.INSTALL_CANCELLED);
    }

    @Test
    public void testIncompleteInstallAfterRestart() {
        openInstaller();
        mManager = createManager(installedApp());
        Assert.assertFalse(mManager.reconcileInstall());
        assertState(Phase.IDLE, Reason.INSTALL_INCOMPLETE);

        check();
        assertState(Phase.AVAILABLE, null);
        Assert.assertFalse(mManager.reconcileInstall());
        assertState(Phase.AVAILABLE, null);
        int requests = mClient.requests.size();
        download();
        assertState(Phase.READY, null);
        Assert.assertEquals("The APK is used again", requests, mClient.requests.size());
    }

    @Test
    public void testCompletedInstall() {
        openInstaller();
        mHandoff.installedVersionCode = 100002;
        // Android ends the process of the old version.
        mManager = createManager(installedApp());
        Assert.assertTrue(mManager.reconcileInstall());
        mWorker.runAll();
        assertState(Phase.IDLE, null);
        assertFiles();
        Assert.assertFalse("Only reported once", mManager.reconcileInstall());
    }

    @Test
    public void testChangedApkIsNotInstalled() throws Exception {
        check();
        download();
        byte[] changed = APK.clone();
        changed[0]++;
        Files.write(mManager.getApkFile().toPath(), changed);

        mManager.requestInstall();
        mWorker.runAll();
        assertState(Phase.AVAILABLE, Reason.CHECKSUM_MISMATCH);
        assertFiles();
    }

}
