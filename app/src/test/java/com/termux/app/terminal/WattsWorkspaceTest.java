package com.termux.app.terminal;

import android.app.AlertDialog;

import android.view.LayoutInflater;

import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.terminal.TerminalSession;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;


@RunWith(RobolectricTestRunner.class)
public class WattsWorkspaceTest {

    private static final String REMOTE_EXECUTABLE = "/opt/watts/bin/watts-cli";

    private final LauncherSettings mSettings = new LauncherSettings(RuntimeEnvironment.getApplication());
    private final SshDestination mHost = SshDestination.parse("me@workstation");
    private final WattsCommand mCommand = WattsCommand.cloud(mHost, REMOTE_EXECUTABLE);
    private final TerminalSession mSession = TerminalFixtures.createSessionWithoutEmulator();
    private TerminalSession mShown;
    private TermuxService mService;
    private CliWorkspace mWorkspace;
    private CliProfile mProfile;

    @Before
    public void setUp() {
        mService = Robolectric.buildService(TermuxService.class).get();
        mWorkspace = mService.getCliWorkspace();
        ReflectionHelpers.setField(mSession, "mShellPid", 123);
        mSettings.setRemoteHost(mHost);
        Assert.assertTrue(mSettings.setRemoteExecutable(REMOTE_EXECUTABLE));
        Assert.assertTrue(mSettings.setLocalExecutable("/missing/watts-cli"));
        mProfile = mSettings.getProfiles().get(0);
    }

    private TermuxActivity createActivity() {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        activity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        DrawerLayout drawer = new DrawerLayout(activity);
        drawer.setId(R.id.drawer_layout);
        LayoutInflater.from(activity).inflate(R.layout.view_shortcut_bar, drawer);
        activity.getWindow().setContentView(drawer);
        ReflectionHelpers.setField(activity, "mTermuxService", mService);
        ReflectionHelpers.setField(activity, "mTermuxTerminalSessionActivityClient",
            new TermuxTerminalSessionActivityClient(activity) {
                @Override
                public void setCurrentSession(TerminalSession session) {
                    mShown = session;
                }

                @Override
                public TerminalSession addNewSession(String executable, String[] args, boolean failsafe, String name) {
                    throw new AssertionError("CLI should reuse its existing session");
                }
            });
        return activity;
    }

    private void settleStartup() {
        ShadowLooper.idleMainLooper(CliWorkspace.STARTUP_GRACE_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    @Test
    public void testTemporaryChoiceResumesDirectlyAfterActivityRecreation() {
        mWorkspace.register(mSession, mCommand);
        mWorkspace.select(mSession, mProfile, mSettings, false);
        TermuxActivity activity = createActivity();
        new CliLauncher(activity, mSettings, SshRecovery.create(activity, WattsCommand.SSH_EXECUTABLE)).open();

        Assert.assertSame(mSession, mShown);
        Assert.assertNull(ShadowAlertDialog.getLatestAlertDialog());
        Assert.assertEquals(LaunchMode.ASK, mSettings.getLaunchMode());
        ReflectionHelpers.setField(mSession, "mShellPid", -1);
        Assert.assertNull(mWorkspace.getSelected());
        Assert.assertNull(mWorkspace.findRunning(mCommand));
    }

    @Test
    public void testPersistentChoiceSurvivesNewWorkspaceAndResetKeepsConfiguration() {
        mWorkspace.register(mSession, mCommand);
        mWorkspace.select(mSession, mProfile, mSettings, true);
        settleStartup();
        LauncherSettings reloaded = new LauncherSettings(RuntimeEnvironment.getApplication());
        Assert.assertEquals(LaunchMode.CLOUD, reloaded.getLaunchMode());
        Assert.assertNull(new CliWorkspace().getSelected());

        reloaded.resetLaunchMode();
        Assert.assertNull(mWorkspace.getSelected());
        Assert.assertEquals(LaunchMode.ASK, mSettings.getLaunchMode());
        Assert.assertEquals(REMOTE_EXECUTABLE, mSettings.getRemoteExecutable());
        Assert.assertEquals(mHost.toString(), mSettings.getRemoteHost().toString());
        Assert.assertEquals("/missing/watts-cli", mSettings.getLocalExecutable());
        Assert.assertSame(mSession, mWorkspace.findRunning(WattsCommand.cloud(mHost, REMOTE_EXECUTABLE)));
    }

    @Test
    public void testResetTemporaryChoiceOpensSelectorAndSelectingRemoteResumes() {
        mWorkspace.register(mSession, mCommand);
        mWorkspace.select(mSession, mProfile, mSettings, false);
        mSettings.resetLaunchMode();

        TermuxActivity activity = createActivity();
        CliLauncher launcher = new CliLauncher(activity, mSettings,
            SshRecovery.create(activity, WattsCommand.SSH_EXECUTABLE));
        launcher.open();
        AlertDialog chooser = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertTrue(chooser.isShowing());
        Assert.assertFalse(chooser.findViewById(R.id.watts_launcher_local).isEnabled());
        chooser.findViewById(R.id.watts_launcher_cloud).performClick();
        Assert.assertSame(mSession, mShown);
        Assert.assertTrue(mSession.isRunning());
    }

    @Test
    public void testLongPressAlwaysOpensSelector() {
        mWorkspace.register(mSession, mCommand);
        mWorkspace.select(mSession, mProfile, mSettings, false);

        TermuxActivity activity = createActivity();
        new ShortcutBarController(activity).onCreate();
        Assert.assertTrue(activity.findViewById(R.id.shortcut_watts).performLongClick());
        AlertDialog chooser = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertTrue(chooser.isShowing());
        chooser.cancel();
        Assert.assertSame(mSession, mWorkspace.getSelected());
    }

    @Test
    public void testFailedStartAndResetDuringStartupDoNotSaveMode() {
        mWorkspace.select(null, mProfile, mSettings, true);
        Assert.assertNull(mWorkspace.getSelected());

        mWorkspace.register(mSession, mCommand);
        mWorkspace.select(mSession, mProfile, mSettings, true);
        ReflectionHelpers.setField(mSession, "mShellPid", -1);
        settleStartup();
        Assert.assertNull(mWorkspace.getSelected());
        Assert.assertEquals(LaunchMode.ASK, mSettings.getLaunchMode());

        ReflectionHelpers.setField(mSession, "mShellPid", 124);
        mWorkspace.register(mSession, mCommand);
        mWorkspace.select(mSession, mProfile, mSettings, true);
        mSettings.resetLaunchMode();
        settleStartup();
        Assert.assertEquals(LaunchMode.ASK, mSettings.getLaunchMode());
        Assert.assertTrue(mSession.isRunning());
    }
}
