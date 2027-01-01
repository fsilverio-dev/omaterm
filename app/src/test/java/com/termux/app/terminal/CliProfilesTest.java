package com.termux.app.terminal;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.terminal.TerminalSession;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class CliProfilesTest {
    private final Context mContext = RuntimeEnvironment.getApplication();
    private final LauncherSettings mSettings = new LauncherSettings(mContext);
    private final SshDestination mHost = SshDestination.parse("user@workstation:2222");

    @Rule public final TemporaryFolder mFiles = new TemporaryFolder();

    @Test
    public void legacyWattsPreferencesRemainAuthoritative() {
        mContext.getSharedPreferences(LauncherSettings.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putString("watts_launch_mode", "cloud")
            .putString("watts_remote_host", mHost.toString())
            .putString("watts_remote_executable", "~/.local/bin/watts-cli")
            .putString("watts_local_executable", "~/bin/watts-cli").apply();

        CliProfile remembered = mSettings.getRememberedProfile();
        assertEquals(CliProfile.WATTS, remembered.id);
        assertEquals(LaunchMode.CLOUD, remembered.mode);
        assertEquals(mHost.toString(), remembered.host.toString());
        assertEquals("~/.local/bin/watts-cli", remembered.executable);
        assertTrue(profile(CliProfile.WATTS, LaunchMode.LOCAL).executable.endsWith("/home/bin/watts-cli"));
        assertArrayEquals(new String[]{"-t", "-p", "2222", "--", "user@workstation", "~/.local/bin/watts-cli"},
            WattsCommand.forProfile(remembered, remembered.host).getArguments());
    }

    @Test
    public void builtInAndCustomConfigurationsSurviveReload() {
        assertEquals("codex", profile(CliProfile.CODEX, LaunchMode.CLOUD).executable);
        assertEquals("claude", profile(CliProfile.CLAUDE, LaunchMode.CLOUD).executable);
        CliProfile claude = new CliProfile(CliProfile.CLAUDE, "Claude Code", LaunchMode.LOCAL, "/bin/my claude",
            Collections.singletonList("--debug"), "/my project", null);
        CliProfile custom = new CliProfile("custom-test", "My tool", LaunchMode.CLOUD, "/opt/my tool",
            Arrays.asList("with spaces", "", "a'b"), "~/my project", mHost);
        mSettings.addSavedHost(mHost);
        assertTrue(mSettings.saveProfile(claude));
        assertTrue(mSettings.saveProfile(custom));
        mSettings.deleteProfile(claude);

        LauncherSettings reloaded = new LauncherSettings(mContext);
        List<CliProfile> profiles = reloaded.getProfiles();
        assertEquals(5, profiles.size());
        assertEquals("/bin/my claude", profiles.get(3).executable);
        CliProfile restored = profiles.get(4);
        assertEquals(custom.id, restored.id);
        assertEquals(custom.name, restored.name);
        assertEquals(custom.arguments, restored.arguments);
        assertEquals(custom.directory, restored.directory);
        assertEquals(mHost.toString(), restored.host.toString());

        SshDestination replacement = SshDestination.parse("replacement");
        reloaded.replaceSavedHost(mHost.toString(), replacement);
        assertEquals("replacement", profile(custom.id, LaunchMode.CLOUD).host.toString());
        reloaded.removeSavedHost("replacement");
        assertNull(profile(custom.id, LaunchMode.CLOUD).host);
    }

    @Test
    public void interactiveCommandsKeepArgumentsAndDirectoryLiteral() throws Exception {
        CliProfile codex = profile(CliProfile.CODEX, LaunchMode.CLOUD);
        assertArrayEquals(new String[]{"-t", "-p", "2222", "--", "user@workstation", "exec 'codex'"},
            WattsCommand.forProfile(codex, mHost).getArguments());
        assertEquals("exec 'claude'", remoteCommand(profile(CliProfile.CLAUDE, LaunchMode.CLOUD)));
        CliProfile remote = new CliProfile("custom-test", "Remote CLI", LaunchMode.CLOUD, "/opt/CLI tools/cli",
            Arrays.asList("a b", "'; $(touch marker)", "$HOME", ""), "~/Project files", mHost);
        assertTrue(remote.isValid());
        assertEquals("CDPATH= cd \"$HOME\"/'Project files' && exec '/opt/CLI tools/cli' 'a b' ''\\''; $(touch marker)' '$HOME' ''",
            remoteCommand(remote));

        File executable = mFiles.newFile("local tool");
        File directory = mFiles.newFolder("local project");
        assertTrue(executable.setExecutable(true));
        CliProfile local = new CliProfile("local-test", "Local CLI", LaunchMode.LOCAL, executable.getPath(),
            remote.arguments, directory.getPath(), null);
        assertTrue(local.isValid());
        assertTrue(local.isLocalAvailable());
        WattsCommand command = WattsCommand.forProfile(local, null);
        assertEquals(executable.getPath(), command.getExecutable());
        assertEquals(directory.getPath(), command.workingDirectory);
        assertArrayEquals(remote.arguments.toArray(new String[0]), command.getArguments());
        assertTrue(executable.setExecutable(false));
        assertFalse(local.isLocalAvailable());
    }

    @Test
    public void selectionPersistenceAndEditingLeaveSessionsOpen() {
        CliWorkspace workspace = new CliWorkspace();
        CliProfile watts = profile(CliProfile.WATTS, LaunchMode.CLOUD);
        CliProfile codex = profile(CliProfile.CODEX, LaunchMode.CLOUD);
        TerminalSession wattsSession = runningSession();
        TerminalSession codexSession = runningSession();
        workspace.register(wattsSession, WattsCommand.forProfile(watts, mHost));
        workspace.register(codexSession, WattsCommand.forProfile(codex, mHost));

        assertSame(wattsSession, workspace.findRunning(WattsCommand.forProfile(watts, mHost)));
        assertSame(codexSession, workspace.findRunning(WattsCommand.forProfile(codex, mHost)));
        assertNull(workspace.findRunning(WattsCommand.forProfile(codex, SshDestination.parse("another-host"))));
        assertSame(codexSession, workspace.findRunningRemote(codex));
        assertNull(workspace.findRunningRemote(profile(CliProfile.WATTS, LaunchMode.LOCAL)));
        CliProfile custom = new CliProfile("custom-test", "My Codex", LaunchMode.CLOUD, "codex",
            Collections.emptyList(), "", mHost);
        assertNull(workspace.findRunning(WattsCommand.forProfile(custom, mHost)));

        mSettings.addSavedHost(mHost);
        codex = codex.withHost(mHost);
        assertTrue(mSettings.saveProfile(codex));
        workspace.select(codexSession, codex, mSettings, false);
        assertSame(codexSession, workspace.getSelected());
        assertNull(mSettings.getRememberedProfile());
        workspace.select(codexSession, codex, mSettings, true);
        settleStartup();
        CliProfile remembered = new LauncherSettings(mContext).getRememberedProfile();
        assertEquals(CliProfile.CODEX, remembered.id);
        assertEquals(mHost.toString(), remembered.host.toString());

        mSettings.resetLaunchMode();
        assertNull(workspace.getSelected());
        assertNull(mSettings.getRememberedProfile());
        assertTrue(codexSession.isRunning());
        assertTrue(wattsSession.isRunning());

        assertTrue(mSettings.saveProfile(custom));
        TerminalSession customSession = runningSession();
        workspace.register(customSession, WattsCommand.forProfile(custom, mHost));
        workspace.select(customSession, custom, mSettings, true);
        settleStartup();
        CliProfile edited = new CliProfile(custom.id, "Renamed", LaunchMode.CLOUD, "/bin/other",
            custom.arguments, "", mHost);
        assertTrue(mSettings.saveProfile(edited));
        assertEquals(custom.id, mSettings.getRememberedProfile().id);
        assertEquals("Renamed", mSettings.getRememberedProfile().name);
        assertNull(workspace.findRunning(WattsCommand.forProfile(edited, mHost)));
        assertTrue(customSession.isRunning());
        mSettings.deleteProfile(edited);
        assertNull(mSettings.getRememberedProfile());
        assertTrue(workspace.manages(customSession));
        assertTrue(customSession.isRunning());
    }

    @Test
    public void delayedRemoteFailureRestoresEarlierDefault() {
        mSettings.setLaunchMode(LaunchMode.LOCAL);
        CliProfile codex = profile(CliProfile.CODEX, LaunchMode.CLOUD);
        CliWorkspace workspace = new CliWorkspace();
        TerminalSession session = runningSession();
        workspace.register(session, WattsCommand.forProfile(codex, mHost));
        workspace.select(session, codex, mSettings, true);
        settleStartup();
        assertEquals(CliProfile.CODEX, mSettings.getRememberedProfile().id);
        workspace.select(session, codex, mSettings, true);

        ReflectionHelpers.setField(session, "mShellPid", -1);
        ReflectionHelpers.setField(session, "mShellExitStatus", 127);
        workspace.onFinished(session);
        assertNull(workspace.getSelected());
        assertEquals(CliProfile.WATTS, mSettings.getRememberedProfile().id);
        assertEquals(LaunchMode.LOCAL, mSettings.getRememberedProfile().mode);
    }

    @Test
    public void rememberedHostsArePerProfileAndFollowChanges() {
        SshDestination otherHost = SshDestination.parse("other@laptop");
        mSettings.addSavedHost(mHost);
        mSettings.addSavedHost(otherHost);
        CliProfile codex = profile(CliProfile.CODEX, LaunchMode.CLOUD).withHost(mHost);
        CliProfile claude = profile(CliProfile.CLAUDE, LaunchMode.CLOUD).withHost(otherHost);
        assertTrue(mSettings.saveProfile(codex));
        assertTrue(mSettings.saveProfile(claude));
        mSettings.rememberProfile(codex, mHost);

        LauncherSettings recreated = new LauncherSettings(mContext);
        assertEquals(mHost.toString(), recreated.availableCliHost(recreated.getRememberedProfile()).toString());
        assertEquals(otherHost.toString(), recreated.availableCliHost(profile(CliProfile.CLAUDE, LaunchMode.CLOUD)).toString());
        assertTrue(recreated.saveProfile(codex.withHost(otherHost)));
        assertEquals(otherHost.toString(), recreated.availableCliHost(recreated.getRememberedProfile()).toString());

        recreated.removeSavedHost(otherHost.toString());
        assertNull(recreated.availableCliHost(recreated.getRememberedProfile()));
        assertNull(recreated.availableCliHost(profile(CliProfile.CLAUDE, LaunchMode.CLOUD)));
        assertNull(recreated.availableCliHost(profile(CliProfile.WATTS, LaunchMode.LOCAL).withHost(mHost)));
    }

    @Test
    public void rememberingProfileDoesNotSaveOneTimeHost() {
        mSettings.addSavedHost(mHost);
        CliProfile codex = profile(CliProfile.CODEX, LaunchMode.CLOUD);
        CliWorkspace workspace = new CliWorkspace();
        TerminalSession session = runningSession();
        workspace.register(session, WattsCommand.forProfile(codex, mHost));
        workspace.select(session, codex, mSettings, true);
        settleStartup();

        LauncherSettings recreated = new LauncherSettings(mContext);
        assertEquals(CliProfile.CODEX, recreated.getRememberedProfile().id);
        assertNull(recreated.getRememberedProfile().host);
        assertSame(session, workspace.findRunningRemote(recreated.getRememberedProfile()));
    }

    @Test
    public void selectorLaunchesAndResumesLocalProfileAndDisablesMissingExecutable() throws Exception {
        File executable = mFiles.newFile("codex");
        assertTrue(executable.setExecutable(true));
        CliProfile codex = new CliProfile(CliProfile.CODEX, "Codex", LaunchMode.LOCAL,
            executable.getPath(), Collections.singletonList("argument with spaces"), mFiles.getRoot().getPath(), null);
        assertTrue(mSettings.saveProfile(codex));
        assertTrue(mSettings.saveProfile(new CliProfile("missing", "Missing CLI", LaunchMode.LOCAL, "/missing/cli",
            Collections.emptyList(), "", null)));

        TermuxService service = Robolectric.buildService(TermuxService.class).get();
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        activity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        DrawerLayout drawer = new DrawerLayout(activity);
        drawer.setId(R.id.drawer_layout);
        LayoutInflater.from(activity).inflate(R.layout.view_shortcut_bar, drawer);
        activity.getWindow().setContentView(drawer);
        ReflectionHelpers.setField(activity, "mTermuxService", service);
        TerminalSession session = runningSession();
        int[] starts = {0};
        TerminalSession[] shown = {null};
        ReflectionHelpers.setField(activity, "mTermuxTerminalSessionActivityClient",
            new TermuxTerminalSessionActivityClient(activity) {
                @Override
                public void setCurrentSession(TerminalSession selected) {
                    shown[0] = selected;
                }

                @Override
                TerminalSession addNewSession(String path, String[] argv, boolean failsafe, String name, String cwd) {
                    starts[0]++;
                    assertEquals(executable.getPath(), path);
                    assertArrayEquals(new String[]{"argument with spaces"}, argv);
                    assertEquals(mFiles.getRoot().getPath(), cwd);
                    return session;
                }

                @Override
                public void termuxSessionListNotifyUpdated() {}
            });

        CliLauncher launcher = new CliLauncher(activity, mSettings,
            SshRecovery.create(activity, WattsCommand.SSH_EXECUTABLE));
        launcher.open();
        AlertDialog selector = ShadowAlertDialog.getLatestAlertDialog();
        ViewGroup rows = selector.findViewById(R.id.cli_profile_rows);
        assertEquals("Codex", ((TextView) rows.getChildAt(0).findViewById(R.id.ssh_host_title)).getText());
        assertFalse(rows.getChildAt(2).isEnabled());
        rows.getChildAt(2).performClick();
        assertEquals(0, starts[0]);
        rows.getChildAt(0).performClick();
        assertEquals(1, starts[0]);
        launcher.open();
        assertSame(session, shown[0]);
        launcher.choose();
        selector = ShadowAlertDialog.getLatestAlertDialog();
        ((ViewGroup) selector.findViewById(R.id.cli_profile_rows)).getChildAt(0).performClick();
        assertEquals(1, starts[0]);
    }

    @Test
    public void remoteSelectorRemembersHostAndSkipsPickerOnSubsequentLaunches() {
        mSettings.addSavedHost(mHost);
        TermuxService service = Robolectric.buildService(TermuxService.class).get();
        int[] starts = {0};
        TerminalSession[] selected = {null};
        CliLauncher launcher = remoteLauncher(service, starts, selected);
        launcher.choose();
        selectCodex();
        AlertDialog picker = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(picker.isShowing());
        ((ViewGroup) picker.findViewById(R.id.ssh_hosts_list)).getChildAt(0).performClick();
        assertEquals(1, starts[0]);

        CliLauncher recreated = remoteLauncher(service, starts, selected);
        recreated.choose();
        selectCodex();
        assertEquals(1, starts[0]);
        assertNotNull(selected[0]);
        assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing());

        CliLauncher restarted = remoteLauncher(Robolectric.buildService(TermuxService.class).get(), starts, selected);
        restarted.choose();
        selectCodex();
        assertEquals(2, starts[0]);
        assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing());
    }

    private CliLauncher remoteLauncher(TermuxService service, int[] starts, TerminalSession[] selected) {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        activity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        DrawerLayout drawer = new DrawerLayout(activity);
        drawer.setId(R.id.drawer_layout);
        activity.getWindow().setContentView(drawer);
        ReflectionHelpers.setField(activity, "mTermuxService", service);
        ReflectionHelpers.setField(activity, "mTermuxTerminalSessionActivityClient",
            new TermuxTerminalSessionActivityClient(activity) {
                @Override
                public void setCurrentSession(TerminalSession session) {
                    selected[0] = session;
                }

                @Override
                public TerminalSession addNewSession(String path, String[] argv, boolean failsafe, String name) {
                    starts[0]++;
                    assertEquals(WattsCommand.SSH_EXECUTABLE.getPath(), path);
                    assertEquals("Codex · " + mHost, name);
                    assertArrayEquals(WattsCommand.forProfile(profile(CliProfile.CODEX, LaunchMode.CLOUD), mHost)
                        .getArguments(), argv);
                    return runningSession();
                }

                @Override
                public void termuxSessionListNotifyUpdated() {}
            });
        SshRecovery recovery = new SshRecovery(activity, WattsCommand.SSH_EXECUTABLE,
            executable -> new SshHealth.Result(SshHealth.Status.HEALTHY, ""), Runnable::run, Runnable::run,
            new SshRecovery.Sessions() {
                @Override public boolean showRunningInstall() { return false; }
                @Override public void startInstall(WattsCommand command) { fail("Unexpected SSH installation"); }
            });
        return new CliLauncher(activity, new LauncherSettings(activity), recovery);
    }

    private static void selectCodex() {
        AlertDialog selector = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(selector.isShowing());
        ((ViewGroup) selector.findViewById(R.id.cli_profile_rows)).getChildAt(0).performClick();
    }

    private CliProfile profile(String id, LaunchMode mode) {
        for (CliProfile profile : mSettings.getProfiles())
            if (id.equals(profile.id) && mode == profile.mode) return profile;
        throw new AssertionError(id);
    }

    private String remoteCommand(CliProfile profile) {
        String[] arguments = WattsCommand.forProfile(profile, mHost).getArguments();
        return arguments[arguments.length - 1];
    }

    private static TerminalSession runningSession() {
        TerminalSession session = TerminalFixtures.createSessionWithoutEmulator();
        ReflectionHelpers.setField(session, "mShellPid", 123);
        return session;
    }

    private static void settleStartup() {
        ShadowLooper.idleMainLooper(CliWorkspace.STARTUP_GRACE_MS, TimeUnit.MILLISECONDS);
    }
}
