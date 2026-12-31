package com.termux.app.terminal;

import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;

@RunWith(RobolectricTestRunner.class)
public class WattsCommandTest {

    private static final String SSH = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh";

    @Rule
    public final TemporaryFolder mRoot = new TemporaryFolder();

    private static WattsCommand cloud(String host, String remoteExecutable) {
        SshDestination destination = SshDestination.parse(host);
        Assert.assertNotNull(host, destination);
        WattsCommand command = WattsCommand.cloud(destination, remoteExecutable);
        Assert.assertNotNull(remoteExecutable, command);
        return command;
    }

    /** A command as it is after TermuxSession has started it, where the first argument is the process name. */
    private static ExecutionCommand started(String executable, String... arguments) {
        ExecutionCommand command = new ExecutionCommand();
        command.executable = executable;
        command.arguments = arguments;
        return command;
    }

    @Test
    public void testCloudArguments() {
        WattsCommand command = cloud("workstation", "watts");
        Assert.assertEquals(SSH, command.getExecutable());
        Assert.assertArrayEquals(new String[]{"-t", "--", "workstation", "watts"}, command.getArguments());

        Assert.assertArrayEquals(new String[]{"-t", "-p", "2222", "--", "me@10.0.0.2", "~/.local/bin/watts"},
            cloud("me@10.0.0.2:2222", "~/.local/bin/watts").getArguments());
    }

    @Test
    public void testRemoteExecutableIsPassedUnchanged() {
        // In particular ~/ must be left for the remote shell, and not become the home of this device.
        for (String executable : new String[]{LauncherSettings.DEFAULT_REMOTE_EXECUTABLE, "~/.local/bin/watts-cli", "/opt/watts/bin/watts-cli"}) {
            Assert.assertArrayEquals(new String[]{"-t", "--", "workstation", executable},
                cloud("workstation", executable).getArguments());
        }
    }

    @Test
    public void testValidRemoteExecutables() {
        for (String executable : new String[]{"watts", "watts-0.3_a+b", "watts.exe", "/usr/bin/watts", "~/.local/bin/watts", "~/watts"})
            Assert.assertTrue(executable, WattsCommand.isValidRemoteExecutable(executable));
    }

    @Test
    public void testInvalidRemoteExecutables() {
        SshDestination destination = SshDestination.parse("workstation");
        Assert.assertNotNull(destination);
        String[] executables = {
            null, "", " ", "/", "~", "~/", "/usr/bin/", "bin/watts", "./watts", "/usr/../watts", "/usr/./watts", "~/..",
            "//watts", "~root/watts", "-oProxyCommand=id", "--", "A=b",
            // Arguments and shell syntax.
            "watts --yolo", "watts;id", "watts&&id", "watts|id", "$(id)", "`id`", "$HOME/watts", "watts\nid", "watts\n",
            "'watts'", "\"watts\"", "wat*", "watts>f", "~/watts#", "C:\\watts.exe", "/bin/{a,b}", "watts\0"
        };
        for (String executable : executables) {
            Assert.assertFalse(executable, WattsCommand.isValidRemoteExecutable(executable));
            Assert.assertNull(executable, WattsCommand.cloud(destination, executable));
        }
    }

    @Test
    public void testLocalSessions() {
        WattsCommand command = WattsCommand.local(new File("/bin/watts"));
        Assert.assertEquals("/bin/watts", command.getExecutable());
        Assert.assertEquals(0, command.getArguments().length);

        Assert.assertTrue(command.matches(started("/bin/watts", "watts")));
        // A script, which is run by its interpreter.
        Assert.assertTrue(command.matches(started("/bin/bash", "bash", "/bin/watts")));

        Assert.assertFalse(command.matches(started("/bin/bash", "-bash")));
        Assert.assertFalse(command.matches(started("/bin/other", "other")));
        Assert.assertFalse(command.matches(started("/bin/watts", "watts", "--version")));
    }

    @Test
    public void testShellAsLocalExecutableIsNotAnOrdinaryShell() {
        WattsCommand command = WattsCommand.local(new File("/bin/bash"));
        Assert.assertFalse(command.matches(started("/bin/bash", "-bash")));
        Assert.assertTrue(command.matches(started("/bin/bash", "bash")));
    }

    @Test
    public void testCloudSessions() {
        WattsCommand command = cloud("workstation", "watts");
        ExecutionCommand session = started(SSH, "ssh", "-t", "--", "workstation", "watts");
        Assert.assertTrue(command.matches(session));

        // The name is not part of the identity.
        session.shellName = "renamed";
        Assert.assertTrue(command.matches(session));

        Assert.assertFalse(cloud("desktop", "watts").matches(session));
        Assert.assertFalse(cloud("me@workstation", "watts").matches(session));
        Assert.assertFalse(cloud("workstation:2222", "watts").matches(session));
        Assert.assertFalse(cloud("workstation", "/usr/bin/watts").matches(session));
    }

    @Test
    public void testLocalCloudAndSshSessionsAreDistinct() {
        ExecutionCommand local = started("/bin/watts", "watts");
        ExecutionCommand cloud = started(SSH, "ssh", "-t", "--", "workstation", "watts");
        ExecutionCommand ssh = started(SSH, "ssh", "--", "workstation");
        ssh.shellName = "WATTS Cloud: workstation";

        WattsCommand localCommand = WattsCommand.local(new File("/bin/watts"));
        Assert.assertFalse(localCommand.matches(cloud));
        Assert.assertFalse(localCommand.matches(ssh));

        WattsCommand cloudCommand = cloud("workstation", "watts");
        Assert.assertFalse(cloudCommand.matches(local));
        Assert.assertFalse(cloudCommand.matches(ssh));

        Assert.assertEquals("workstation", WattsCommand.getCloudDestination(cloud));
        Assert.assertNull(WattsCommand.getCloudDestination(local));
        Assert.assertNull(WattsCommand.getCloudDestination(ssh));
        Assert.assertNull(WattsCommand.getCloudDestination(started(SSH, "ssh", "-p", "2222", "--", "workstation")));
        Assert.assertNull(WattsCommand.getCloudDestination(new ExecutionCommand()));
    }

    @Test
    public void testCloudDestinationWithPort() {
        Assert.assertEquals("me@workstation", WattsCommand.getCloudDestination(
            started(SSH, "ssh", "-t", "-p", "2222", "--", "me@workstation", "watts")));
    }

    @Test
    public void testIsRunnable() throws Exception {
        File file = mRoot.newFile("watts");
        Assert.assertTrue(file.setExecutable(true));
        Assert.assertTrue(WattsCommand.isRunnable(file));

        Assert.assertTrue(file.setExecutable(false));
        Assert.assertFalse(WattsCommand.isRunnable(file));
        Assert.assertFalse(WattsCommand.isRunnable(new File(mRoot.getRoot(), "missing")));
        Assert.assertFalse(WattsCommand.isRunnable(mRoot.getRoot()));
        Assert.assertFalse(WattsCommand.isRunnable(new File("watts")));
    }

}
