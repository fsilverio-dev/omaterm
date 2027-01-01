package com.termux.app.terminal;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.io.File;

/** Starts or resumes interactive CLI profiles through the terminal service. */
final class CliLauncher {

    private final TermuxActivity mActivity;
    private final LauncherSettings mSettings;
    private final SshRecovery mRecovery;

    CliLauncher(TermuxActivity activity, LauncherSettings settings, SshRecovery recovery) {
        mActivity = activity;
        mSettings = settings;
        mRecovery = recovery;
    }

    void open() {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        TerminalSession selected = service.getCliWorkspace().getSelected();
        if (selected != null) {
            showSession(selected);
            return;
        }
        CliProfile remembered = mSettings.getRememberedProfile();
        if (remembered == null) choose();
        else launch(remembered, false);
    }

    void choose() {
        CliDialogs.showProfiles(mActivity, mSettings.getProfiles(), this::launch);
    }

    private void launch(CliProfile profile, boolean remember) {
        if (profile.mode == LaunchMode.LOCAL) {
            WattsCommand command = WattsCommand.forProfile(profile, null);
            if (resume(profile, command, remember)) return;
            if (!profile.isLocalAvailable()) {
                if (CliProfile.WATTS.equals(profile.id)) {
                    CliDialogs.showLocalUnavailable(mActivity, profile.localExecutable(), () ->
                        mActivity.getTermuxTerminalSessionClient().addNewSession(false, null));
                } else {
                    CliDialogs.showError(mActivity, R.string.title_cli_launch_failed,
                        mActivity.getString(R.string.msg_cli_unavailable, profile.localExecutable()));
                }
                return;
            }
            if (command.workingDirectory != null) {
                File directory = new File(command.workingDirectory);
                if (!directory.isDirectory() || !directory.canExecute()) {
                    CliDialogs.showError(mActivity, R.string.title_cli_launch_failed,
                        mActivity.getString(R.string.msg_cli_directory_missing, directory.getPath()));
                    return;
                }
            }
            start(profile, command, remember);
            return;
        }

        SshDestination host = mSettings.availableCliHost(profile);
        if (host != null) {
            launchRemote(profile, host, remember);
            return;
        }

        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        CliWorkspace workspace = service.getCliWorkspace();
        TerminalSession running = workspace.findRunningRemote(profile);
        if (running != null) {
            showSession(running);
            workspace.select(running, profile, mSettings, remember);
            return;
        }

        Object revision = LauncherSettings.launchModeRevision;
        mRecovery.runIfHealthy(() -> {
            if (revision != LauncherSettings.launchModeRevision) return;
            SshHostPicker.pick(mActivity, R.string.title_cli_select_host, mSettings, null, true,
                (selectedHost, rememberHost) -> {
                    if (revision != LauncherSettings.launchModeRevision) return;
                    CliProfile selectedProfile = profile.withHost(selectedHost);
                    if (rememberHost && mSettings.saveProfile(selectedProfile)) {
                        launchRemote(selectedProfile, selectedHost, remember);
                    } else {
                        launchRemote(profile, selectedHost, remember);
                    }
                });
        });
    }

    private void launchRemote(CliProfile profile, SshDestination host, boolean remember) {
        if (!profile.isValid()) {
            CliDialogs.showError(mActivity, R.string.title_cli_launch_failed,
                mActivity.getString(R.string.msg_cli_invalid_profile));
            return;
        }
        WattsCommand command = WattsCommand.forProfile(profile, host);
        if (resume(profile, command, remember)) return;
        Object revision = LauncherSettings.launchModeRevision;
        mRecovery.runIfHealthy(() -> {
            if (revision == LauncherSettings.launchModeRevision && !resume(profile, command, remember))
                start(profile, command, remember);
        });
    }

    private void start(CliProfile profile, WattsCommand command, boolean remember) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        String name = profile.name;
        if (command.remoteHost != null) {
            name = mActivity.getString(R.string.session_name_remote_cli, name, command.remoteHost);
        } else if (CliProfile.WATTS.equals(profile.id)) {
            name = mActivity.getString(R.string.watts_local);
        }
        TermuxTerminalSessionActivityClient client = mActivity.getTermuxTerminalSessionClient();
        TerminalSession session = command.workingDirectory == null ?
            client.addNewSession(command.getExecutable(), command.getArguments(), false, name) :
            client.addNewSession(command.getExecutable(), command.getArguments(), false, name, command.workingDirectory);
        if (session == null) return;
        CliWorkspace workspace = service.getCliWorkspace();
        workspace.register(session, command);
        workspace.select(session, profile, mSettings, remember);
        client.termuxSessionListNotifyUpdated();
    }

    private boolean resume(CliProfile profile, WattsCommand command, boolean remember) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return false;
        CliWorkspace workspace = service.getCliWorkspace();
        TerminalSession session = workspace.findRunning(command);
        if (session == null) return false;

        showSession(session);
        workspace.select(session, profile, mSettings, remember);
        return true;
    }

    private void showSession(TerminalSession session) {
        mActivity.getTermuxTerminalSessionClient().setCurrentSession(session);
        mActivity.getDrawer().closeDrawers();
    }

    static void onCurrentSessionFinished(TermuxActivity activity, TermuxSession session) {
        TermuxService service = activity.getTermuxService();
        if (service == null) return;
        TerminalSession terminal = session.getTerminalSession();
        SshDestination host = service.getCliWorkspace().remoteHost(terminal);
        int status = terminal.getExitStatus();
        if (host == null || status == 0) return;

        int message = status == WattsCommand.EXIT_STATUS_SSH_FAILED ? R.string.msg_watts_cloud_connection_failed :
            status == WattsCommand.EXIT_STATUS_NOT_EXECUTABLE || status == WattsCommand.EXIT_STATUS_NOT_FOUND ?
            R.string.msg_cli_remote_executable_failed : R.string.msg_cli_remote_failed;
        CliDialogs.showError(activity, R.string.title_cli_launch_failed, activity.getString(message, host.toString(), status));
    }
}
