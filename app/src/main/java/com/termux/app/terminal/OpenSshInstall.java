package com.termux.app.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.shell.command.ExecutionCommand;

import java.io.File;

/**
 * The commands that install or repair OpenSSH with the package manager. They run in a visible terminal session, only
 * after the user confirms, and apt asks before it changes anything. Keys and configuration are not touched.
 */
final class OpenSshInstall {

    static final String SESSION_NAME = "openssh";

    // The openssh package does not require a new enough openssl, so it must be named to be upgraded with it.
    static final String INSTALL = "apt-get update && apt-get install openssh openssl";
    static final String REPAIR_OPENSSL = "apt-get update && apt-get install --reinstall openssl openssh";
    static final String REINSTALL = "apt-get update && apt-get install --reinstall openssh";

    private OpenSshInstall() {}

    /**
     * Get the command that repairs {@code sshExecutable} for {@code result}, or {@code null} if the package manager
     * cannot be run either. It is next to ssh in the prefix.
     */
    @Nullable
    static WattsCommand getCommand(@NonNull File sshExecutable, @NonNull SshHealth.Result result) {
        File bin = sshExecutable.getParentFile();
        File shell = new File(bin, "sh");
        if (!WattsCommand.isRunnable(shell) || !WattsCommand.isRunnable(new File(bin, "apt-get"))) return null;
        String script = result.status == SshHealth.Status.MISSING ? INSTALL :
            result.isOpenSslMismatch() ? REPAIR_OPENSSL : REINSTALL;
        return WattsCommand.of(shell, "-c", script);
    }

    /** Whether {@code command} is a session that installs or repairs OpenSSH next to {@code sshExecutable}. */
    static boolean isInstallSession(@NonNull File sshExecutable, @NonNull ExecutionCommand command) {
        File shell = new File(sshExecutable.getParentFile(), "sh");
        for (String script : new String[]{INSTALL, REPAIR_OPENSSL, REINSTALL})
            if (WattsCommand.of(shell, "-c", script).matches(command)) return true;
        return false;
    }

}
