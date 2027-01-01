package com.termux.app.terminal;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.shared.shell.command.ExecutionCommand;

/** What a session runs, decided by the command that it was started with and not by its name, which can be changed. */
public enum SessionKind {

    LOCAL_SHELL(R.drawable.ic_shortcut_shell),
    SSH(R.drawable.ic_shortcut_ssh),
    CLI(R.drawable.ic_shortcut_watts),
    RECOVERY(R.drawable.ic_action_recovery),
    /** Any other command, like a package installation. */
    COMMAND(R.drawable.ic_action_settings);


    private final int mIcon;

    SessionKind(@DrawableRes int icon) {
        mIcon = icon;
    }

    @DrawableRes
    public int getIcon() {
        return mIcon;
    }

    /** Launcher-managed sessions are identified by the terminal service. */
    @NonNull
    static SessionKind of(@NonNull ExecutionCommand command) {
        if (command.isFailsafe) return RECOVERY;
        if (isLocalShell(command)) return LOCAL_SHELL;
        if (WattsCommand.SSH_EXECUTABLE.getPath().equals(command.executable)) return SSH;
        return COMMAND;
    }

    /**
     * The default shell is started as a login shell, whose process name starts with "-". If no login shell could
     * be run, it is the system shell without arguments instead.
     */
    static boolean isLocalShell(@NonNull ExecutionCommand command) {
        String[] arguments = command.arguments;
        if (command.isFailsafe || arguments == null || arguments.length == 0) return false;
        return arguments[0].startsWith("-") ||
            (arguments.length == 1 && "/system/bin/sh".equals(command.executable));
    }

}
