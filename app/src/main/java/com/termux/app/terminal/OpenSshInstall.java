package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

import java.io.File;

/**
 * Offers to install OpenSSH if ssh cannot be run. The installation is the ordinary {@code pkg} one, in a visible
 * terminal session, and only after the user confirms. It never changes the prefix, keys or configuration itself.
 */
final class OpenSshInstall {

    static final String SESSION_NAME = "openssh";

    interface Runner {
        void run(@NonNull WattsCommand command);
    }

    private OpenSshInstall() {}

    /**
     * Get the {@code pkg} command that makes {@code sshExecutable} available, or {@code null} if {@code pkg} cannot
     * be run either. It is next to ssh in the prefix.
     */
    @Nullable
    static WattsCommand getCommand(@NonNull File sshExecutable) {
        File pkg = new File(sshExecutable.getParentFile(), "pkg");
        if (!WattsCommand.isRunnable(pkg)) return null;
        // A file that cannot be run means that the package is damaged, which install does not repair.
        return WattsCommand.of(pkg, sshExecutable.exists() ? "reinstall" : "install", "openssh");
    }

    /** Explain that ssh is missing, and offer to install it if that is possible. */
    static void offer(@NonNull Activity activity, @NonNull File sshExecutable, @NonNull Runner runner) {
        WattsCommand command = getCommand(sshExecutable);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle(R.string.title_ssh_not_installed);
        if (command == null) {
            builder.setMessage(R.string.msg_ssh_no_package_manager)
                .setPositiveButton(android.R.string.ok, null);
        } else {
            builder.setMessage(activity.getString(R.string.msg_ssh_not_installed, "pkg " + command.getArguments()[0]))
                .setPositiveButton(R.string.action_ssh_install, (dialog, which) -> runner.run(command))
                .setNegativeButton(android.R.string.cancel, null);
        }
        builder.show();
    }

    /** Run {@code command} in a new session, or show the one that is already running it. */
    static void runInSession(@NonNull Activity activity, @NonNull WattsCommand command) {
        if (!(activity instanceof TermuxActivity)) return;
        TermuxActivity termuxActivity = (TermuxActivity) activity;
        TermuxService service = termuxActivity.getTermuxService();
        if (service == null) return;

        for (TermuxSession session : service.getTermuxSessions()) {
            if (session.getTerminalSession().isRunning() && command.matches(session.getExecutionCommand())) {
                termuxActivity.getTermuxTerminalSessionClient().setCurrentSession(session.getTerminalSession());
                return;
            }
        }
        termuxActivity.getTermuxTerminalSessionClient().addNewSession(command.getExecutable(),
            command.getArguments(), false, SESSION_NAME);
    }

}
