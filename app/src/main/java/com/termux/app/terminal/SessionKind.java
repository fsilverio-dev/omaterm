package com.termux.app.terminal;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.shared.shell.command.ExecutionCommand;

import java.io.File;
import java.util.regex.Pattern;

/** What a session runs, decided by the command that it was started with and not by its name, which can be changed. */
public enum SessionKind {

    LOCAL_SHELL(R.drawable.ic_shortcut_shell),
    SSH(R.drawable.ic_shortcut_ssh),
    CLI(R.drawable.ic_shortcut_watts),
    RECOVERY(R.drawable.ic_action_recovery),
    /** Any other command, like a package installation. */
    COMMAND(R.drawable.ic_action_settings);

    private static final Pattern DEFAULT_SHELL_NAME = Pattern.compile("Shell \\[[0-9]+]");

    private final int mIcon;

    SessionKind(@DrawableRes int icon) {
        mIcon = icon;
    }

    @DrawableRes
    public int getIcon() {
        return mIcon;
    }

    /** Whether {@code name} is one that OmaTerm gives to a local shell, which already contains a number. */
    static boolean isDefaultShellName(@Nullable String name) {
        return name != null && DEFAULT_SHELL_NAME.matcher(name).matches();
    }

    /** {@code localWattsExecutable} is the configured executable of the local CLI. */
    @NonNull
    static SessionKind of(@NonNull ExecutionCommand command, @NonNull File localWattsExecutable) {
        if (command.isFailsafe) return RECOVERY;
        if (WattsCommand.getCloudDestination(command) != null ||
            WattsCommand.local(localWattsExecutable).matches(command)) return CLI;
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
