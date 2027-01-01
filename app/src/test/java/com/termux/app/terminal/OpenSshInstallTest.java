package com.termux.app.terminal;

import com.termux.shared.shell.command.ExecutionCommand;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;

@RunWith(RobolectricTestRunner.class)
public class OpenSshInstallTest {

    private static final String LINKER_ERROR = "CANNOT LINK EXECUTABLE \"ssh\": library \"libcrypto.so.4\" not found: "
        + "needed by main executable";

    @Rule
    public final TemporaryFolder mBin = new TemporaryFolder();

    private File mSsh;

    @Before
    public void setUp() {
        mSsh = new File(mBin.getRoot(), "ssh");
    }

    private void createTools() throws Exception {
        Assert.assertTrue(mBin.newFile("sh").setExecutable(true));
        Assert.assertTrue(mBin.newFile("apt-get").setExecutable(true));
    }

    private String getScript(SshHealth.Status status, String diagnostics) {
        WattsCommand command = OpenSshInstall.getCommand(mSsh, new SshHealth.Result(status, diagnostics));
        Assert.assertNotNull(command);
        Assert.assertEquals("-c", command.getArguments()[0]);
        return command.getArguments()[1];
    }

    @Test
    public void testNoCommandWithoutPackageManager() {
        Assert.assertNull(OpenSshInstall.getCommand(mSsh, new SshHealth.Result(SshHealth.Status.MISSING, "")));
    }

    @Test
    public void testCommandDependsOnTheProblem() throws Exception {
        createTools();
        Assert.assertEquals(OpenSshInstall.INSTALL, getScript(SshHealth.Status.MISSING, ""));
        Assert.assertEquals(OpenSshInstall.REPAIR_OPENSSL, getScript(SshHealth.Status.BROKEN, LINKER_ERROR));
        Assert.assertEquals(OpenSshInstall.REINSTALL, getScript(SshHealth.Status.BROKEN, "Exit status 1"));
        Assert.assertEquals(OpenSshInstall.REINSTALL, getScript(SshHealth.Status.BROKEN,
            "CANNOT LINK EXECUTABLE \"ssh\": library \"libedit.so\" not found"));
    }

    /** apt must ask before it changes something, and must not upgrade everything. */
    @Test
    public void testCommandsAreNotAutomatic() {
        for (String script : new String[]{OpenSshInstall.INSTALL, OpenSshInstall.REPAIR_OPENSSL,
            OpenSshInstall.REINSTALL}) {
            Assert.assertFalse(script, script.contains(" -y") || script.contains("--yes") || script.contains("upgrade"));
        }
    }

    @Test
    public void testInstallSessionIsRecognized() {
        ExecutionCommand command = new ExecutionCommand();
        command.executable = new File(mBin.getRoot(), "sh").getPath();
        command.arguments = new String[]{"sh", "-c", OpenSshInstall.REPAIR_OPENSSL};
        Assert.assertTrue(OpenSshInstall.isInstallSession(mSsh, command));

        command.arguments = new String[]{"sh", "-c", "ls"};
        Assert.assertFalse(OpenSshInstall.isInstallSession(mSsh, command));
    }

}
