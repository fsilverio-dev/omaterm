package com.termux.app.terminal;

import com.termux.shared.shell.command.ExecutionCommand;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;

/** Checks which sessions are local shells, since only those are resumed by the Shell shortcut. */
@RunWith(RobolectricTestRunner.class)
public class SessionKindTest {

    private static final File WATTS = new File("/data/bin/watts-cli");

    private static SessionKind of(String executable, String... arguments) {
        ExecutionCommand command = new ExecutionCommand();
        command.executable = executable;
        command.arguments = arguments;
        return SessionKind.of(command, WATTS);
    }

    @Test
    public void testKinds() {
        Assert.assertEquals(SessionKind.LOCAL_SHELL, of("/data/bin/bash", "-bash"));
        Assert.assertEquals(SessionKind.LOCAL_SHELL, of("/system/bin/sh", "sh"));
        Assert.assertEquals(SessionKind.SSH, of(WattsCommand.SSH_EXECUTABLE.getPath(), "ssh", "--", "me@host"));
        Assert.assertEquals(SessionKind.CLI, of(WATTS.getPath(), "watts-cli"));
        Assert.assertEquals(SessionKind.CLI,
            of(WattsCommand.SSH_EXECUTABLE.getPath(), "ssh", "-t", "--", "me@host", "watts-cli"));
        Assert.assertEquals(SessionKind.COMMAND, of("/data/bin/pkg", "pkg", "install", "openssh"));

        ExecutionCommand recovery = new ExecutionCommand();
        recovery.isFailsafe = true;
        recovery.executable = "/system/bin/sh";
        recovery.arguments = new String[]{"sh"};
        Assert.assertEquals(SessionKind.RECOVERY, SessionKind.of(recovery, WATTS));
        Assert.assertFalse(SessionKind.isLocalShell(recovery));
    }

    @Test
    public void testDefaultShellNames() {
        Assert.assertTrue(SessionKind.isDefaultShellName("Shell [0]"));
        Assert.assertTrue(SessionKind.isDefaultShellName("Shell [12]"));
        Assert.assertFalse(SessionKind.isDefaultShellName("Shell"));
        Assert.assertFalse(SessionKind.isDefaultShellName("my Shell [0]"));
        Assert.assertFalse(SessionKind.isDefaultShellName(null));
    }

}
