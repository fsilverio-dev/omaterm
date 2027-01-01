package com.termux.app.terminal;

import com.termux.shared.termux.terminal.TermuxTerminalSessionClientBase;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

public final class TerminalFixtures {

    private TerminalFixtures() {}

    /** Create a session with an emulator, but without starting a process, which needs the native library. */
    public static TerminalSession createSession(int columns, int rows, int transcriptRows) throws Exception {
        TermuxTerminalSessionClientBase client = new TermuxTerminalSessionClientBase();
        TerminalSession session = createSessionWithoutEmulator();
        Field field = TerminalSession.class.getDeclaredField("mEmulator");
        field.setAccessible(true);
        field.set(session, new TerminalEmulator(session, columns, rows, 10, 20, transcriptRows, client));
        return session;
    }

    /** Create a session like one that was not shown yet. */
    public static TerminalSession createSessionWithoutEmulator() {
        return new TerminalSession("/bin/false", "/", new String[0], new String[0], null,
            new TermuxTerminalSessionClientBase());
    }

    /** Mark a synthetic CLI session as already launched and selected. */
    public static void selectCliSession(CliWorkspace workspace, TerminalSession session, LauncherSettings settings,
                                        SshDestination host) {
        settings.setRemoteHost(host);
        CliProfile profile = settings.getProfiles().get(0);
        workspace.register(session, WattsCommand.forProfile(profile, host));
        workspace.select(session, profile, settings, false);
    }

    /** Process {@code output} like that of a program. */
    public static void append(TerminalSession session, String output) {
        byte[] bytes = output.getBytes(StandardCharsets.UTF_8);
        session.getEmulator().append(bytes, bytes.length);
    }

}
