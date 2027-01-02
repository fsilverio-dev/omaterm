package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/** The SSH and WATTS Cloud shortcuts share one instance of this. */
@RunWith(RobolectricTestRunner.class)
public class SshRecoveryTest {

    @Rule
    public final TemporaryFolder mPrefix = new TemporaryFolder();

    private final List<WattsCommand> mInstalls = new ArrayList<>();
    private final List<Runnable> mBackground = new ArrayList<>();
    private final AtomicInteger mRuns = new AtomicInteger();
    private SshHealth.Status mStatus = SshHealth.Status.HEALTHY;
    private int mChecks;
    private boolean mIsInstalling;
    private SshRecovery mRecovery;

    @Before
    public void setUp() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        File bin = mPrefix.newFolder("bin");
        for (String name : new String[]{"sh", "apt-get", "ssh"}) {
            File file = new File(bin, name);
            Assert.assertTrue(file.createNewFile() && file.setExecutable(true));
        }
        mRecovery = new SshRecovery(activity, new File(bin, "ssh"), ssh -> {
            mChecks++;
            return new SshHealth.Result(mStatus, "diagnostics");
        }, mBackground::add, Runnable::run, new SshRecovery.Sessions() {
            @Override
            public boolean showRunningInstall() {
                return mIsInstalling;
            }

            @Override
            public void startInstall(@NonNull WattsCommand command) {
                mInstalls.add(command);
                mIsInstalling = true;
            }
        });
    }

    private void run() {
        mRecovery.runIfHealthy(mRuns::incrementAndGet);
    }

    private void finishChecks() {
        while (!mBackground.isEmpty()) mBackground.remove(0).run();
        ShadowLooper.idleMainLooper();
    }

    private static AlertDialog getDialog() {
        return (AlertDialog) ShadowAlertDialog.getLatestAlertDialog();
    }

    private void click(int button) {
        getDialog().getButton(button).performClick();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void testProductionWorkspaceCaptureAndControllerCancellation() throws Exception {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        ReflectionHelpers.setField(activity, "mIsVisible", true);
        TerminalView terminal = new TerminalView(activity, null);
        ReflectionHelpers.setField(activity, "mTerminalView", terminal);
        TerminalSession first = TerminalFixtures.createSession(80, 24, 100);
        TerminalSession second = TerminalFixtures.createSession(80, 24, 100);
        terminal.attachSession(first);

        ShortcutBarController controller = new ShortcutBarController(activity);
        SshRecovery recovery = ReflectionHelpers.getField(controller, "mSshRecovery");
        ReflectionHelpers.setField(recovery, "mBackground", (Executor) mBackground::add);
        ReflectionHelpers.setField(recovery, "mProbe", (SshRecovery.Probe) ssh ->
            new SshHealth.Result(SshHealth.Status.HEALTHY, "fixture"));

        // Without the controller registered, only the production workspace capture can reject this result.
        recovery.runIfHealthy(mRuns::incrementAndGet);
        Assert.assertEquals(1, mBackground.size());
        terminal.attachSession(second);
        activity.onWorkspaceChanged();
        terminal.attachSession(first);
        activity.onWorkspaceChanged();
        finishChecks();
        Assert.assertEquals(0, mRuns.get());
        recovery.runIfHealthy(mRuns::incrementAndGet);
        Assert.assertEquals(1, mRuns.get());

        ReflectionHelpers.setField(activity, "mShortcutBarController", controller);
        recovery.onInstallFinished(false); // Queue a fresh check and attach a request to it.
        recovery.runIfHealthy(mRuns::incrementAndGet);
        Assert.assertNotNull(ReflectionHelpers.getField(recovery, "mPendingResult"));
        activity.onWorkspaceChanged();
        Assert.assertNull(ReflectionHelpers.getField(recovery, "mPendingResult"));
        finishChecks();
        Assert.assertEquals(1, mRuns.get());
    }

    @Test
    public void testCancelledActionDoesNotPreventReusingHealthyProbe() {
        run();
        mRecovery.cancelPendingAction();
        finishChecks();
        Assert.assertEquals(0, mRuns.get());

        run();
        Assert.assertEquals(1, mRuns.get());
        Assert.assertEquals(1, mChecks);
    }

    @Test
    public void testCancelledProbeCannotShowDialogAndWorkspaceChangeDismissesShownDialog() {
        mStatus = SshHealth.Status.MISSING;
        run();
        mRecovery.cancelPendingAction();
        finishChecks();
        Assert.assertNull(getDialog());

        run();
        finishChecks();
        AlertDialog dialog = getDialog();
        Assert.assertTrue(dialog.isShowing());
        mRecovery.cancelPendingAction();
        Assert.assertFalse(dialog.isShowing());
        Assert.assertTrue(mInstalls.isEmpty());
    }

    @Test
    public void testHealthyRunsAndIsNotCheckedAgain() {
        run();
        run();
        Assert.assertEquals("Not on the calling thread", 0, mRuns.get());
        finishChecks();
        Assert.assertEquals("The second tap was ignored", 1, mRuns.get());

        run();
        Assert.assertEquals(2, mRuns.get());
        Assert.assertEquals(1, mChecks);
    }

    @Test
    public void testBackgroundInstallResultCanBeReusedByAnExplicitRequest() {
        mRecovery.onInstallFinished(false);
        run();
        finishChecks();

        Assert.assertEquals(1, mChecks);
        Assert.assertEquals(1, mRuns.get());
    }

    @Test
    public void testPackageChangeIsCheckedAgain() throws Exception {
        run();
        finishChecks();
        Assert.assertTrue(mPrefix.newFolder("lib").setLastModified(1000000000000L));
        run();
        finishChecks();
        Assert.assertEquals(2, mChecks);
    }

    @Test
    public void testRepairNeedsConfirmationAndOnlyStartsOnce() {
        mStatus = SshHealth.Status.BROKEN;
        run();
        finishChecks();
        Assert.assertTrue(mInstalls.isEmpty());
        AlertDialog dialog = getDialog();
        run();
        finishChecks();
        Assert.assertSame("No second dialog", dialog, getDialog());

        click(DialogInterface.BUTTON_POSITIVE);
        run();
        finishChecks();
        Assert.assertEquals(1, mInstalls.size());
        Assert.assertEquals(0, mRuns.get());
    }

    @Test
    public void testInstallationIsCheckedAfterwards() {
        mStatus = SshHealth.Status.MISSING;
        run();
        finishChecks();
        click(DialogInterface.BUTTON_POSITIVE);
        Assert.assertEquals(OpenSshInstall.INSTALL, mInstalls.get(0).getArguments()[1]);

        mIsInstalling = false;
        mStatus = SshHealth.Status.BROKEN;
        mRecovery.onInstallFinished(true);
        finishChecks();
        Assert.assertTrue("Not reported as repaired", getDialog().isShowing());

        click(DialogInterface.BUTTON_NEGATIVE);
        mStatus = SshHealth.Status.HEALTHY;
        mRecovery.onInstallFinished(true);
        finishChecks();
        run();
        Assert.assertEquals(1, mRuns.get());
    }

    @Test
    public void testNothingIsOfferedWithoutPackageManager() {
        Assert.assertTrue(new File(mPrefix.getRoot(), "bin/apt-get").delete());
        mStatus = SshHealth.Status.MISSING;
        run();
        finishChecks();
        String message = ((TextView) getDialog().findViewById(android.R.id.message)).getText().toString();
        Assert.assertTrue(message, message.contains("apt"));
        click(DialogInterface.BUTTON_POSITIVE);
        Assert.assertTrue(mInstalls.isEmpty());
    }

    @Test
    public void testInconclusiveOffersNoRepair() {
        mStatus = SshHealth.Status.INCONCLUSIVE;
        run();
        finishChecks();
        click(DialogInterface.BUTTON_NEUTRAL);
        Assert.assertEquals(1, mRuns.get());
        Assert.assertTrue(mInstalls.isEmpty());
    }

}
