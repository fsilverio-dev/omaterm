package com.termux.app.terminal;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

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
        LaunchMode mode = mSettings.getLaunchMode();
        if (mode == LaunchMode.ASK)
            choose(false);
        else
            launch(mode, false);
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
        String localSummary = mActivity.getString(WattsCommand.isRunnable(getLocalExecutable()) ?
            R.string.msg_watts_local : R.string.msg_watts_local_not_found);

        WattsDialogs.showChooser(mActivity, cloudSummary, localSummary, (mode, remember) -> {
            if (remember) mSettings.setLaunchMode(mode);
            launch(mode, chooseHost);
        });
    }

    private void launch(@NonNull LaunchMode mode, boolean chooseHost) {
        if (mode == LaunchMode.LOCAL) {
            launchLocal();
            return;
        }

        SshDestination host = mSettings.getRemoteHost();
        if (host != null && !chooseHost) {
            launchCloud(host);
        } else {
            mRecovery.runIfHealthy(() ->
                // The first host is remembered unless the user opts out. Later ones only replace it if asked to.
                SshHostPicker.pick(mActivity, R.string.title_watts_select_host, mSettings, host, host == null,
                    (selectedHost, remember) -> {
                        if (remember) mSettings.setRemoteHost(selectedHost);
                        launchCloud(selectedHost);
                    }));
        }
    }

    private void launchLocal() {
        File executable = getLocalExecutable();
        WattsCommand command = WattsCommand.local(executable);
        if (resume(command)) return;

        if (!WattsCommand.isRunnable(executable)) {
            WattsDialogs.showLocalUnavailable(mActivity, executable, () ->
                mActivity.getTermuxTerminalSessionClient().addNewSession(false, null));
            return;
        }
        start(command, mActivity.getString(R.string.watts_local));
    }

    private void launchCloud(@NonNull SshDestination host) {
        String remoteExecutable = mSettings.getRemoteExecutable();
        WattsCommand command = WattsCommand.cloud(host, remoteExecutable);
        if (command == null) {
            WattsDialogs.showError(mActivity, R.string.title_watts_cloud_failed,
                mActivity.getString(R.string.error_watts_invalid_remote_executable));
            return;
        }

        if (resume(command)) return;
        mRecovery.runIfHealthy(() ->
            start(command, mActivity.getString(R.string.session_name_watts_cloud, host.toString())));
    }

    @NonNull
    private File getLocalExecutable() {
        return mSettings.resolveLocalExecutable(LauncherSettings.readLocalExecutableProperty());
    }

    private void start(@NonNull WattsCommand command, @NonNull String sessionName) {
        mActivity.getTermuxTerminalSessionClient().addNewSession(command.getExecutable(), command.getArguments(),
            false, sessionName);
    }

    /** Switch to the running session of {@code command}, if there is one. */
    private boolean resume(@NonNull WattsCommand command) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return false;

        for (TermuxSession session : service.getTermuxSessions()) {
            if (session.getTerminalSession().isRunning() && command.matches(session.getExecutionCommand())) {
                mActivity.getTermuxTerminalSessionClient().setCurrentSession(session.getTerminalSession());
                mActivity.getDrawer().closeDrawers();
                return true;
            }
        }
        return false;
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
