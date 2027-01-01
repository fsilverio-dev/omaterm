package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.shell.command.environment.TermuxShellEnvironment;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

import java.io.File;
import java.util.concurrent.Executor;

/**
 * Runs actions that need ssh only if it works, and otherwise explains why and offers to install or repair it. Shared by
 * the SSH and WATTS Cloud shortcuts, so that only one check, dialog or installation exists at a time. Must be used on
 * the main thread.
 */
final class SshRecovery {

    private static final String LOG_TAG = "SshRecovery";

    interface Probe {
        /** Called in the background. */
        @NonNull
        SshHealth.Result check(@NonNull File ssh);
    }

    /** The terminal sessions. */
    interface Sessions {
        /** Show the running installation, if there is one, and return whether there is. */
        boolean showRunningInstall();

        void startInstall(@NonNull WattsCommand command);
    }

    private final Activity mActivity;
    private final File mSsh;
    private final Probe mProbe;
    private final Executor mBackground;
    private final Executor mMain;
    private final Sessions mSessions;

    private boolean mIsChecking;
    @Nullable private AlertDialog mDialog;
    /** The state of the packages for which ssh worked, or {@code null}. */
    @Nullable private String mHealthyState;

    SshRecovery(@NonNull Activity activity, @NonNull File ssh, @NonNull Probe probe, @NonNull Executor background,
                @NonNull Executor main, @NonNull Sessions sessions) {
        mActivity = activity;
        mSsh = ssh;
        mProbe = probe;
        mBackground = background;
        mMain = main;
        mSessions = sessions;
    }

    @NonNull
    static SshRecovery create(@NonNull TermuxActivity activity, @NonNull File ssh) {
        Handler handler = new Handler(Looper.getMainLooper());
        return new SshRecovery(activity, ssh,
            executable -> SshHealth.check(executable,
                new TermuxShellEnvironment().getEnvironment(activity.getApplicationContext(), false),
                SshHealth.TIMEOUT_MILLIS),
            runnable -> new Thread(runnable, "ssh-health").start(),
            handler::post,
            new Sessions() {
                @Override
                public boolean showRunningInstall() {
                    TermuxService service = activity.getTermuxService();
                    if (service == null) return false;
                    for (TermuxSession session : service.getTermuxSessions()) {
                        if (session.getTerminalSession().isRunning() &&
                            OpenSshInstall.isInstallSession(ssh, session.getExecutionCommand())) {
                            activity.getTermuxTerminalSessionClient().setCurrentSession(session.getTerminalSession());
                            activity.getDrawer().closeDrawers();
                            return true;
                        }
                    }
                    return false;
                }

                @Override
                public void startInstall(@NonNull WattsCommand command) {
                    activity.getTermuxTerminalSessionClient().addNewSession(command.getExecutable(),
                        command.getArguments(), false, OpenSshInstall.SESSION_NAME);
                }
            });
    }

    /** Run {@code action} if ssh works. Further calls are ignored while it is checked or a dialog is shown. */
    void runIfHealthy(@NonNull Runnable action) {
        if (mIsChecking || (mDialog != null && mDialog.isShowing())) return;
        if (mSessions.showRunningInstall()) return;

        if (getPackageState().equals(mHealthyState)) {
            action.run();
            return;
        }
        check(result -> {
            if (result.status == SshHealth.Status.HEALTHY) action.run();
            else explain(result, action);
        });
    }

    /** Should be called when an installation session ends, since only a check shows whether it worked. */
    void onInstallFinished() {
        mHealthyState = null;
        if (mIsChecking) return;
        check(result -> {
            if (result.status == SshHealth.Status.HEALTHY)
                Toast.makeText(mActivity, R.string.msg_ssh_works, Toast.LENGTH_LONG).show();
            else
                explain(result, null);
        });
    }

    private interface ResultHandler {
        void handle(@NonNull SshHealth.Result result);
    }

    private void check(@NonNull ResultHandler handler) {
        mIsChecking = true;
        mBackground.execute(() -> {
            // Taken before, so that a change during the check is noticed.
            String state = getPackageState();
            SshHealth.Result result;
            try {
                result = mProbe.check(mSsh);
            } catch (RuntimeException e) {
                Logger.logStackTraceWithMessage(LOG_TAG, "Failed to check ssh", e);
                result = new SshHealth.Result(SshHealth.Status.INCONCLUSIVE, "");
            }
            SshHealth.Result checked = result;
            mMain.execute(() -> {
                mIsChecking = false;
                mHealthyState = checked.status == SshHealth.Status.HEALTHY ? state : null;
                if (mActivity.isFinishing() || mActivity.isDestroyed()) return;
                handler.handle(checked);
            });
        });
    }

    /**
     * Changes when ssh or a library is installed, upgraded or removed. The package manager database changes with every
     * operation, and the library directory with every replaced file.
     */
    @NonNull
    private String getPackageState() {
        File prefix = mSsh.getParentFile().getParentFile();
        StringBuilder state = new StringBuilder();
        for (File file : new File[]{mSsh, new File(prefix, "lib"), new File(prefix, "var/lib/dpkg/status")})
            state.append(file.lastModified()).append(':').append(file.length()).append(';');
        return state.toString();
    }

    /** @param action What to run if the user continues anyway, which is only offered if nothing is known. */
    private void explain(@NonNull SshHealth.Result result, @Nullable Runnable action) {
        if (!result.diagnostics.isEmpty()) Logger.logError(LOG_TAG, "ssh -V failed: " + result.diagnostics);
        AlertDialog.Builder builder = new AlertDialog.Builder(mActivity).setNegativeButton(android.R.string.cancel, null);

        if (result.status == SshHealth.Status.INCONCLUSIVE) {
            builder.setTitle(R.string.title_ssh_not_verified)
                .setMessage(R.string.msg_ssh_not_verified);
            if (action != null) {
                builder.setPositiveButton(R.string.action_ssh_check_again, (d, which) -> {
                    mDialog = null;
                    runIfHealthy(action);
                }).setNeutralButton(R.string.action_ssh_continue, (d, which) -> action.run());
            }
        } else {
            boolean isMissing = result.status == SshHealth.Status.MISSING;
            WattsCommand command = OpenSshInstall.getCommand(mSsh, result);
            String message = isMissing ? mActivity.getString(R.string.msg_ssh_not_installed) :
                mActivity.getString(R.string.msg_ssh_broken, result.diagnostics);
            message += "\n\n" + (command == null ? mActivity.getString(R.string.msg_ssh_no_package_manager) :
                mActivity.getString(R.string.msg_ssh_install_command, command.getArguments()[1]));
            builder.setTitle(isMissing ? R.string.title_ssh_not_installed : R.string.title_ssh_broken)
                .setMessage(message);
            if (command != null) {
                builder.setPositiveButton(isMissing ? R.string.action_ssh_install : R.string.action_ssh_repair,
                    (d, which) -> {
                        mHealthyState = null;
                        if (!mSessions.showRunningInstall()) mSessions.startInstall(command);
                    });
            }
        }
        mDialog = builder.show();
    }

}
