package com.termux.app;

import android.content.Context;

import com.google.common.io.ByteStreams;
import com.termux.BuildConfig;
import com.termux.shared.termux.TermuxConstants;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

/** The script tests need Bash and setsid (util-linux) on the build host. */
@RunWith(RobolectricTestRunner.class)
public class OmaTermShellIntegrationTest {

    private static final String HEADER =
        "\033[32m>_\033[0m \033[1mOmaTerm\033[0m v" + BuildConfig.OMATERM_VERSION_NAME + "\n\n";

    /** The output is not a terminal in these tests, so report that it is one. */
    private static final String FAKE_TERMINAL = "test() { [ \"$1\" = -t ] || builtin test \"$@\"; }\n";

    @Rule
    public final TemporaryFolder mRoot = new TemporaryFolder();

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final Map<String, String> mEnvironment = new HashMap<>();
    private File mHome;
    private File mPrefix;
    private File mBin;
    private File mScript;

    @Before
    public void setUp() throws Exception {
        mHome = mRoot.newFolder("home");
        mPrefix = mRoot.newFolder("usr");
        mBin = mRoot.newFolder("bin");
        mScript = new File(mPrefix, "etc/profile.d/omaterm.sh");
        Assert.assertTrue(mScript.getParentFile().mkdirs());

        // Stands in for the real command, and shows its arguments.
        File clear = new File(mBin, "clear");
        write(clear, "#!/bin/sh\nprintf 'cleared[%s]' \"$*\"\nexit \"${CLEAR_STATUS:-0}\"\n");
        Assert.assertTrue(clear.setExecutable(true));
    }

    private static void write(File file, String content) throws Exception {
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private void initialize() {
        OmaTermShellIntegration.initialize(mContext, mScript, false);
    }

    private String getScript() throws Exception {
        return OmaTermShellIntegration.getScript(mContext);
    }

    /** Set the content that a previous OmaTerm version provided. */
    private void setPreviousScript(String script) {
        Assert.assertTrue(mContext.getSharedPreferences(OmaTermMotd.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putString(OmaTermShellIntegration.KEY_CLEAR_SCRIPT, script).commit());
    }

    private String run(String option, String commands) throws Exception {
        // A new session has no controlling terminal, which an interactive shell would otherwise try to use.
        ProcessBuilder builder = new ProcessBuilder("setsid", "-w", "bash", "--noprofile", "--norc", option, "-c", commands);
        Map<String, String> environment = builder.environment();
        for (String name : new String[]{"SSH_CONNECTION", "SSH_CLIENT", "SSH_TTY", "TERMUX_HUSHLOGIN", "BASH_ENV"})
            environment.remove(name);
        environment.put("HOME", mHome.getPath());
        environment.put("PATH", mBin.getPath() + File.pathSeparator + environment.get("PATH"));
        environment.putAll(mEnvironment);
        // Without a terminal, an interactive Bash writes job control warnings to stderr.
        File errors = mRoot.newFile();
        Process process = builder.redirectError(errors).start();
        process.getOutputStream().close();
        String output = new String(ByteStreams.toByteArray(process.getInputStream()), StandardCharsets.UTF_8);
        Assert.assertEquals(read(errors), 0, process.waitFor());
        return output;
    }

    /** Run commands in an interactive shell which has read the script. */
    private String runInteractive(String commands) throws Exception {
        initialize();
        return run("-i", FAKE_TERMINAL + ". '" + mScript + "'\n" + commands);
    }

    @Test
    public void testScriptHasNoPlaceholders() throws Exception {
        String script = getScript();
        Assert.assertTrue(script, script.contains("'" + BuildConfig.OMATERM_VERSION_NAME + "'"));
        Assert.assertFalse(script, script.contains("@OMATERM"));
        Assert.assertFalse(script, script.contains("\r"));
    }

    @Test
    public void testHeaderIsShownAfterClear() throws Exception {
        Assert.assertEquals("cleared[]" + HEADER + "0", runInteractive("clear; printf $?"));
        Assert.assertEquals("cleared[-x]" + HEADER + "0", runInteractive("clear -x; printf $?"));
    }

    @Test
    public void testOtherArgumentsAreUnchanged() throws Exception {
        Assert.assertEquals("cleared[-V]0", runInteractive("clear -V; printf $?"));
        Assert.assertEquals("cleared[-T a  b]0", runInteractive("clear -T 'a  b'; printf $?"));
    }

    @Test
    public void testFailureKeepsStatusAndShowsNoHeader() throws Exception {
        mEnvironment.put("CLEAR_STATUS", "3");
        Assert.assertEquals("cleared[]3", runInteractive("clear; printf $?"));
    }

    @Test
    public void testCommandClearIsStandard() throws Exception {
        Assert.assertEquals("cleared[]", runInteractive("command clear"));
    }

    @Test
    public void testNoHeaderIfOutputIsNotATerminal() throws Exception {
        initialize();
        Assert.assertEquals("cleared[]", run("-i", ". '" + mScript + "'\nclear"));
    }

    @Test
    public void testHushlogin() throws Exception {
        mEnvironment.put("TERMUX_HUSHLOGIN", "1");
        Assert.assertEquals("cleared[]", runInteractive("clear"));

        mEnvironment.clear();
        write(new File(mHome, ".hushlogin"), "");
        Assert.assertEquals("cleared[]", runInteractive("clear"));
    }

    @Test
    public void testNotDefinedInSshAndNonInteractiveShells() throws Exception {
        initialize();
        String commands = FAKE_TERMINAL + ". '" + mScript + "'\ndeclare -F clear || printf none";
        Assert.assertEquals("clear\n", run("-i", commands));
        Assert.assertEquals("none", run("+i", commands));

        mEnvironment.put("SSH_CONNECTION", "192.0.2.1 1 192.0.2.2 8022");
        Assert.assertEquals("none", run("-i", commands));
    }

    @Test
    public void testExistingAliasAndFunctionAreKept() throws Exception {
        initialize();
        String source = ". '" + mScript + "'\n";
        Assert.assertEquals("alias", run("-i", FAKE_TERMINAL + "alias clear='printf alias'\n" + source + "clear"));
        Assert.assertEquals("function", run("-i", FAKE_TERMINAL + "clear() { printf function; }\n" + source + "clear"));
    }

    /** Checks the assumption that the bundled upstream profile reads the script, and does so before ~/.bashrc. */
    @Test
    public void testBundledProfile() throws Exception {
        String profile;
        // Downloaded by the build. Gradle runs unit tests in the module directory.
        try (ZipFile bootstrap = new ZipFile("src/main/cpp/bootstrap-x86_64.zip")) {
            Assert.assertNull(bootstrap.getEntry("etc/profile.d/omaterm.sh"));
            try (InputStream in = bootstrap.getInputStream(bootstrap.getEntry("etc/profile"))) {
                profile = new String(ByteStreams.toByteArray(in), StandardCharsets.UTF_8);
            }
        }
        // The profile has absolute device paths for both directories, and does not use $HOME to find .bashrc.
        Assert.assertTrue(profile, profile.contains(TermuxConstants.TERMUX_PREFIX_DIR_PATH));
        Assert.assertTrue(profile, profile.contains(TermuxConstants.TERMUX_HOME_DIR_PATH));
        File file = new File(mPrefix, "etc/profile");
        write(file, profile
            .replace(TermuxConstants.TERMUX_PREFIX_DIR_PATH, mPrefix.getPath())
            .replace(TermuxConstants.TERMUX_HOME_DIR_PATH, mHome.getPath()));
        initialize();
        String commands = FAKE_TERMINAL + ". '" + file + "'\nclear";

        Assert.assertEquals("cleared[]" + HEADER, run("-i", commands));

        write(new File(mHome, ".bashrc"), "clear() { printf custom; }\n");
        Assert.assertEquals("custom", run("-i", commands));

        write(new File(mHome, ".bashrc"), "alias clear='clear -x'\n");
        Assert.assertEquals("cleared[-x]" + HEADER, run("-i", commands));
    }

    @Test
    public void testExistingFileIsPreserved() throws Exception {
        write(mScript, "# custom\n");
        initialize();
        Assert.assertEquals("# custom\n", read(mScript));
        initialize();
        Assert.assertEquals("# custom\n", read(mScript));
    }

    @Test
    public void testDanglingSymlinkIsPreserved() throws Exception {
        Path target = new File(mHome, "missing.sh").toPath();
        Files.createSymbolicLink(mScript.toPath(), target);
        initialize();
        Assert.assertEquals(target, Files.readSymbolicLink(mScript.toPath()));
        Assert.assertFalse(Files.exists(target, LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    public void testUnmodifiedFileIsUpdated() throws Exception {
        setPreviousScript("# previous\n");
        write(mScript, "# previous\n");
        initialize();
        Assert.assertEquals(getScript(), read(mScript));
        Assert.assertArrayEquals(new String[]{"omaterm.sh"}, mScript.getParentFile().list());
    }

    @Test
    public void testModifiedFileIsNotUpdated() throws Exception {
        setPreviousScript("# previous\n");
        write(mScript, "# modified\n");
        initialize();
        Assert.assertEquals("# modified\n", read(mScript));
    }

    @Test
    public void testDeletedFileIsOnlyRecreatedInNewPrefix() throws Exception {
        initialize();
        Assert.assertTrue(mScript.delete());
        initialize();
        Assert.assertFalse(mScript.exists());

        setPreviousScript("# previous\n");
        initialize();
        Assert.assertFalse(mScript.exists());

        OmaTermShellIntegration.initialize(mContext, mScript, true);
        Assert.assertEquals(getScript(), read(mScript));
    }

    @Test
    public void testMissingDirectoryIsIgnoredAndRetried() throws Exception {
        Assert.assertTrue(mScript.getParentFile().delete());
        initialize();
        Assert.assertFalse(mScript.getParentFile().exists());

        Assert.assertTrue(mScript.getParentFile().mkdir());
        initialize();
        Assert.assertEquals(getScript(), read(mScript));
    }

}
