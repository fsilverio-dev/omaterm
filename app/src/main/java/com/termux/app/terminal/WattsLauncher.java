package com.termux.app.terminal;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.io.File;

/**
 * Starts or resumes WATTS sessions, either on this device or on a remote host over ssh. Sessions are created
 * and tracked by the existing session client and service.
 */
final class WattsLauncher {

    private final TermuxActivity mActivity;
    private final LauncherSettings mSettings;

    /** Only WATTS Cloud needs ssh, which {@code recovery} checks. */
    private final SshRecovery mRecovery;

    WattsLauncher(@NonNull TermuxActivity activity, @NonNull LauncherSettings settings, @NonNull SshRecovery recovery) {
        mActivity = activity;
        mSettings = settings;
        mRecovery = recovery;
    }

    /** Launch with the preferred mode, or ask for one. */
    void open() {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        TerminalSession selected = service.getWattsWorkspace().getSelected();
        if (selected != null) {
            showSession(selected);
            return;
        }

        LaunchMode mode = mSettings.getLaunchMode();
        if (mode == LaunchMode.ASK)
            choose(false);
        else
            launch(mode, false, false);
    }

    /** Ask for the mode, and for the host of WATTS Cloud, even if there are remembered ones. */
    void choose() {
        choose(true);
    }

    private void choose(boolean chooseHost) {
        SshDestination host = mSettings.getRemoteHost();
        String cloudSummary = host == null ? mActivity.getString(R.string.msg_watts_cloud_no_host) :
            mActivity.getString(chooseHost ? R.string.msg_watts_cloud_change_host : R.string.msg_watts_cloud_host,
                host.toString());
        boolean localAvailable = WattsCommand.isRunnable(getLocalExecutable());
        String localSummary = mActivity.getString(localAvailable ?
            R.string.msg_watts_local : R.string.msg_watts_local_not_found);

        WattsDialogs.showChooser(mActivity, cloudSummary, localSummary, localAvailable,
            (mode, remember) -> launch(mode, chooseHost, remember));
    }

    private void launch(@NonNull LaunchMode mode, boolean chooseHost, boolean rememberMode) {
        if (mode == LaunchMode.LOCAL) {
            launchLocal(rememberMode);
            return;
        }

        SshDestination host = mSettings.getRemoteHost();
        if (host != null && !chooseHost) {
            launchCloud(host, rememberMode);
        } else {
            mRecovery.runIfHealthy(() ->
                // The first host is remembered unless the user opts out. Later ones only replace it if asked to.
                SshHostPicker.pick(mActivity, R.string.title_watts_select_host, mSettings, host, host == null,
                    (selectedHost, remember) -> {
                        if (remember) mSettings.setRemoteHost(selectedHost);
                        launchCloud(selectedHost, rememberMode);
                    }));
        }
    }

    private void launchLocal(boolean rememberMode) {
        File executable = getLocalExecutable();
        WattsCommand command = WattsCommand.local(executable);
        if (resume(command, LaunchMode.LOCAL, rememberMode)) return;

        if (!WattsCommand.isRunnable(executable)) {
            WattsDialogs.showLocalUnavailable(mActivity, executable, () ->
                mActivity.getTermuxTerminalSessionClient().addNewSession(false, null));
            return;
        }
        start(command, LaunchMode.LOCAL, rememberMode, mActivity.getString(R.string.watts_local));
    }

    private void launchCloud(@NonNull SshDestination host, boolean rememberMode) {
        String remoteExecutable = mSettings.getRemoteExecutable();
        WattsCommand command = WattsCommand.cloud(host, remoteExecutable);
        if (command == null) {
            WattsDialogs.showError(mActivity, R.string.title_watts_cloud_failed,
                mActivity.getString(R.string.error_watts_invalid_remote_executable));
            return;
        }

        if (resume(command, LaunchMode.CLOUD, rememberMode)) return;
        Object revision = LauncherSettings.launchModeRevision;
        mRecovery.runIfHealthy(() -> {
            if (revision != LauncherSettings.launchModeRevision ||
                resume(command, LaunchMode.CLOUD, rememberMode)) return;
            start(command, LaunchMode.CLOUD, rememberMode,
                mActivity.getString(R.string.session_name_watts_cloud, host.toString()));
        });
    }

    @NonNull
    private File getLocalExecutable() {
        return mSettings.resolveLocalExecutable(LauncherSettings.readLocalExecutableProperty());
    }

    private void start(@NonNull WattsCommand command, @NonNull LaunchMode mode, boolean rememberMode,
                       @NonNull String sessionName) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        TerminalSession session = mActivity.getTermuxTerminalSessionClient().addNewSession(
            command.getExecutable(), command.getArguments(), false, sessionName);
        if (session == null) return;

        WattsWorkspace workspace = service.getWattsWorkspace();
        workspace.register(session, command);
        workspace.select(session, mode, mSettings, rememberMode);
    }

    /** Switch to a running launcher-managed session for this exact command. */
    private boolean resume(@NonNull WattsCommand command, @NonNull LaunchMode mode, boolean rememberMode) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return false;

        WattsWorkspace workspace = service.getWattsWorkspace();
        TerminalSession session = workspace.findRunning(command);
        if (session == null) return false;

        showSession(session);
        workspace.select(session, mode, mSettings, rememberMode);
        return true;
    }

    private void showSession(@NonNull TerminalSession session) {
        mActivity.getTermuxTerminalSessionClient().setCurrentSession(session);
        mActivity.getDrawer().closeDrawers();
    }

    /**
     * Explain why a WATTS Cloud session failed. Should be called when the current session has finished. The
     * session is kept, since its terminal shows the message of ssh or the remote shell.
     */
    static void onCurrentSessionFinished(@NonNull TermuxActivity activity, @NonNull TermuxSession session) {
        ExecutionCommand command = session.getExecutionCommand();
        String destination = WattsCommand.getCloudDestination(command);
        if (destination == null) return;

        int exitStatus = session.getTerminalSession().getExitStatus();
        if (exitStatus == WattsCommand.EXIT_STATUS_SSH_FAILED) {
            WattsDialogs.showError(activity, R.string.title_watts_cloud_failed,
                activity.getString(R.string.msg_watts_cloud_connection_failed, destination));
        } else if (exitStatus == WattsCommand.EXIT_STATUS_NOT_FOUND || exitStatus == WattsCommand.EXIT_STATUS_NOT_EXECUTABLE) {
            WattsDialogs.showError(activity, R.string.title_watts_cloud_failed,
                activity.getString(R.string.msg_watts_cloud_not_executable,
                    command.arguments[command.arguments.length - 1], destination));
        }
    }

}
