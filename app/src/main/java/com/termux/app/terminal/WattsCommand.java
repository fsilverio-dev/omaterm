package com.termux.app.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

import java.io.File;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * The command of a WATTS session, which is either the local executable or ssh running the remote one.
 *
 * It is also the identity of the session. Sessions are matched by the exact command that they were started
 * with, and not by their name, since users can rename any session.
 */
public final class WattsCommand {

    static final File SSH_EXECUTABLE = new File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, "ssh");

    /** The exit status of ssh if it failed itself. Others are those of the remote command. */
    static final int EXIT_STATUS_SSH_FAILED = 255;
    static final int EXIT_STATUS_NOT_EXECUTABLE = 126;
    static final int EXIT_STATUS_NOT_FOUND = 127;

    private static final int MAX_REMOTE_EXECUTABLE_LENGTH = 512;

    /**
     * Either a command name, or a path starting with {@code /} or {@code ~/}. The ssh protocol passes the
     * command to the shell of the remote user, so anything that a shell may interpret must be rejected,
     * including whitespace. Only the leading {@code ~/} is left for the remote shell to expand.
     */
    private static final Pattern REMOTE_EXECUTABLE_PATTERN = Pattern.compile(
        "[A-Za-z0-9_][A-Za-z0-9_.+-]*|~?(?:/(?!\\.{1,2}(?:/|$))[A-Za-z0-9_.+-]+)+");

    @NonNull private final String mExecutable;
    @NonNull private final String[] mArguments;

    private WattsCommand(@NonNull String executable, @NonNull String... arguments) {
        mExecutable = executable;
        mArguments = arguments;
    }

    /** Any other command, to find its session again with {@link #matches}. */
    @NonNull
    static WattsCommand of(@NonNull File executable, @NonNull String... arguments) {
        return new WattsCommand(executable.getPath(), arguments);
    }

    @NonNull
    static WattsCommand local(@NonNull File executable) {
        return new WattsCommand(executable.getPath());
    }

    /** Returns {@code null} if {@code remoteExecutable} is not valid. */
    @Nullable
    static WattsCommand cloud(@NonNull SshDestination destination, @Nullable String remoteExecutable) {
        if (!isValidRemoteExecutable(remoteExecutable)) return null;

        // Request a terminal, since ssh does not do so by default if there is a command.
        String[] sshArguments = destination.toArguments();
        String[] arguments = new String[sshArguments.length + 2];
        arguments[0] = "-t";
        System.arraycopy(sshArguments, 0, arguments, 1, sshArguments.length);
        arguments[arguments.length - 1] = remoteExecutable;
        return new WattsCommand(SSH_EXECUTABLE.getPath(), arguments);
    }

    boolean sameCommand(@NonNull WattsCommand other) {
        return mExecutable.equals(other.mExecutable) && Arrays.equals(mArguments, other.mArguments);
    }

    public static boolean isValidRemoteExecutable(@Nullable String executable) {
        return executable != null && executable.length() <= MAX_REMOTE_EXECUTABLE_LENGTH &&
            REMOTE_EXECUTABLE_PATTERN.matcher(executable).matches();
    }

    static boolean isRunnable(@NonNull File executable) {
        return executable.isAbsolute() && executable.isFile() && executable.canExecute();
    }

    @NonNull
    String getExecutable() {
        return mExecutable;
    }

    @NonNull
    String[] getArguments() {
        return mArguments.clone();
    }

    /**
     * Check if the session of {@code command} was started with this command. {@link TermuxSession} sets the
     * first argument to the process name. For scripts, it also replaces the executable with the interpreter
     * and passes the script as the next argument.
     */
    boolean matches(@NonNull ExecutionCommand command) {
        String[] arguments = command.arguments == null ? new String[0] : command.arguments;
        // A login shell, in case a shell is configured as the executable.
        if (arguments.length > 0 && arguments[0].startsWith("-")) return false;

        int start;
        if (mExecutable.equals(command.executable))
            start = Math.min(1, arguments.length);
        else if (arguments.length > 1 && mExecutable.equals(arguments[1]))
            start = 2;
        else
            return false;

        return Arrays.equals(mArguments, Arrays.copyOfRange(arguments, start, arguments.length));
    }

    /**
     * Get the ssh destination of a session started with {@link #cloud(SshDestination, String)}, or
     * {@code null} for any other session, including ordinary ssh ones.
     */
    @Nullable
    static String getCloudDestination(@NonNull ExecutionCommand command) {
        String[] arguments = command.arguments;
        if (command.isPluginExecutionCommand || !SSH_EXECUTABLE.getPath().equals(command.executable) ||
            arguments == null || arguments.length < 5) return null;

        int length = arguments.length;
        return "-t".equals(arguments[1]) && "--".equals(arguments[length - 3]) ? arguments[length - 2] : null;
    }

}
