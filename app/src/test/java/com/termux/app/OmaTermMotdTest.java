package com.termux.app;

import android.content.Context;

import com.google.common.io.ByteStreams;
import com.termux.BuildConfig;
import com.termux.R;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

@RunWith(RobolectricTestRunner.class)
public class OmaTermMotdTest {

    private static final String GREEN = "\033[32m";
    private static final String RESET = "\033[0m";

    @Rule
    public final TemporaryFolder mHome = new TemporaryFolder();

    private final Context mContext = RuntimeEnvironment.getApplication();
    private File mDataHome;
    private File mMotd;

    @Before
    public void setUp() {
        mDataHome = new File(mHome.getRoot(), ".termux");
        mMotd = new File(mDataHome, "motd.sh");
    }

    private void initialize() {
        OmaTermMotd.initialize(mContext, mMotd);
    }

    private boolean isInitialized() {
        return mContext.getSharedPreferences(OmaTermMotd.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getBoolean(OmaTermMotd.KEY_MOTD_INITIALIZED, false);
    }

    private void assertDefaultMotd() throws Exception {
        Assert.assertArrayEquals(OmaTermMotd.getScript(mContext), Files.readAllBytes(mMotd.toPath()));
        Assert.assertTrue(mMotd.canExecute());
        Assert.assertTrue(isInitialized());
    }

    @Test
    public void testFreshInstallation() throws Exception {
        Assert.assertFalse(mDataHome.exists());
        initialize();
        assertDefaultMotd();
    }

    @Test
    public void testExistingInstallationWithoutMotd() throws Exception {
        Assert.assertTrue(mDataHome.mkdir());
        File properties = new File(mDataHome, "termux.properties");
        Files.write(properties.toPath(), new byte[]{'#'});

        initialize();

        assertDefaultMotd();
        Assert.assertArrayEquals(new byte[]{'#'}, Files.readAllBytes(properties.toPath()));
    }

    @Test
    public void testCustomMotdIsUnchanged() throws Exception {
        Assert.assertTrue(mDataHome.mkdir());
        byte[] custom = {'#', '!', 0, (byte) 0xff, '\r', '\n'};
        Files.write(mMotd.toPath(), custom);
        Assert.assertTrue(mMotd.setExecutable(false, false));

        initialize();

        Assert.assertArrayEquals(custom, Files.readAllBytes(mMotd.toPath()));
        Assert.assertFalse(mMotd.canExecute());
        Assert.assertTrue(isInitialized());
    }

    @Test
    public void testDirectoryIsPreserved() {
        Assert.assertTrue(mMotd.mkdirs());
        initialize();
        Assert.assertTrue(mMotd.isDirectory());
    }

    @Test
    public void testSymlinkIsPreserved() throws Exception {
        Assert.assertTrue(mDataHome.mkdir());
        Path target = mHome.newFile("custom.sh").toPath();
        Files.write(target, new byte[]{'x'});
        Files.createSymbolicLink(mMotd.toPath(), target);

        initialize();

        Assert.assertEquals(target, Files.readSymbolicLink(mMotd.toPath()));
        Assert.assertArrayEquals(new byte[]{'x'}, Files.readAllBytes(target));
    }

    @Test
    public void testDanglingSymlinkIsPreserved() throws Exception {
        Assert.assertTrue(mDataHome.mkdir());
        Path target = new File(mHome.getRoot(), "missing.sh").toPath();
        Files.createSymbolicLink(mMotd.toPath(), target);

        initialize();

        Assert.assertEquals(target, Files.readSymbolicLink(mMotd.toPath()));
        Assert.assertFalse(Files.exists(target, LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    public void testDeletedMotdIsNotRecreated() {
        initialize();
        Assert.assertTrue(mMotd.delete());
        initialize();
        Assert.assertFalse(mMotd.exists());
    }

    @Test
    public void testDeletedCustomMotdIsNotReplaced() throws Exception {
        Assert.assertTrue(mDataHome.mkdir());
        Assert.assertTrue(mMotd.createNewFile());
        initialize();
        Assert.assertTrue(mMotd.delete());
        initialize();
        Assert.assertFalse(mMotd.exists());
    }

    @Test
    public void testInitializationIsIdempotent() throws Exception {
        initialize();
        Assert.assertTrue(mMotd.setLastModified(1000000000000L));
        initialize();
        assertDefaultMotd();
        Assert.assertEquals(1000000000000L, mMotd.lastModified());
    }

    /** The file that v0.4.0 and v0.5.0 created. */
    private String getPreviousScript(String version) throws Exception {
        String current = BuildConfig.OMATERM_VERSION_NAME;
        String script = new String(OmaTermMotd.getScript(mContext, R.raw.omaterm_motd_v1), StandardCharsets.UTF_8);
        Assert.assertTrue(script, script.contains("'" + current + "'") && script.contains("'WATTS'"));
        return script.replace("'" + current + "'", "'" + version + "'");
    }

    private void writeMotd(String content) throws Exception {
        Assert.assertTrue(mDataHome.isDirectory() || mDataHome.mkdir());
        Files.write(mMotd.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private void setInitialized() {
        mContext.getSharedPreferences(OmaTermMotd.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(OmaTermMotd.KEY_MOTD_INITIALIZED, true).commit();
    }

    @Test
    public void testStockMotdIsUpdated() throws Exception {
        setInitialized();
        String branded = new String(OmaTermMotd.getScript(mContext, R.raw.omaterm_motd_v3), StandardCharsets.UTF_8);
        for (String content : new String[]{getPreviousScript("0.4.0"), getPreviousScript("0.5.0"),
            getPreviousScript("0.5.0-rc.1"), branded,
            branded.replace("'" + BuildConfig.OMATERM_VERSION_NAME + "'", "'0.0.9'")}) {
            writeMotd(content);
            initialize();
            assertDefaultMotd();
            Assert.assertArrayEquals("No temporary file", new String[]{"motd.sh"}, mDataHome.list());
        }
    }

    /** The banner of v0.5.1, which did not list Assistant. */
    @Test
    public void testUnmodifiedPreviousBannerIsMigrated() throws Exception {
        setInitialized();
        String previous = new String(OmaTermMotd.getScript(mContext, R.raw.omaterm_motd_v2), StandardCharsets.UTF_8);
        Assert.assertTrue(previous, previous.contains("'CLI'") && !previous.contains("Assistant"));

        writeMotd(previous.replace("'" + BuildConfig.OMATERM_VERSION_NAME + "'", "'0.5.1'"));
        initialize();
        assertDefaultMotd();

        writeMotd(previous + "echo mine\n");
        initialize();
        Assert.assertEquals(previous + "echo mine\n",
            new String(Files.readAllBytes(mMotd.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void testChangedStockMotdIsUnchanged() throws Exception {
        setInitialized();
        String previous = getPreviousScript("0.4.0");
        for (String content : new String[]{previous + "echo hi\n", previous + "\n", "\n" + previous,
            previous.replace("AI runtime", "My runtime"), previous.replace("'0.4.0'", "'0.4.0' # mine"),
            previous.replace("0.4.0", "$(date)"), previous.replace("0.4.0", ""), previous.trim(), ""}) {
            writeMotd(content);
            initialize();
            Assert.assertEquals(content, new String(Files.readAllBytes(mMotd.toPath()), StandardCharsets.UTF_8));
        }
    }

    @Test
    public void testSymlinkToStockMotdIsPreserved() throws Exception {
        setInitialized();
        String previous = getPreviousScript("0.4.0");
        Assert.assertTrue(mDataHome.mkdir());
        Path target = mHome.newFile("dotfile.sh").toPath();
        Files.write(target, previous.getBytes(StandardCharsets.UTF_8));
        Files.createSymbolicLink(mMotd.toPath(), target);

        initialize();

        Assert.assertEquals(target, Files.readSymbolicLink(mMotd.toPath()));
        Assert.assertEquals(previous, new String(Files.readAllBytes(target), StandardCharsets.UTF_8));
    }

    /** The installer starts the session after this returns, so a failure must not be thrown. */
    @Test
    public void testFailureIsIgnoredAndRetried() throws Exception {
        // A file instead of the directory, so that motd.sh cannot be created.
        Assert.assertTrue(mDataHome.createNewFile());
        initialize();
        Assert.assertTrue(mDataHome.isFile());
        Assert.assertFalse(isInitialized());

        Assert.assertTrue(mDataHome.delete());
        initialize();
        assertDefaultMotd();
    }

    @Test
    public void testScriptUsesTermuxShellAndHasNoPlaceholders() throws Exception {
        String script = new String(OmaTermMotd.getScript(mContext), StandardCharsets.UTF_8);
        Assert.assertTrue(script, script.startsWith("#!/data/data/com.termux/files/usr/bin/sh\n"));
        Assert.assertFalse(script, script.contains("@"));
        Assert.assertFalse(script, script.contains("\r"));
    }

    /** Runs the script with the shell of the build host, since the Termux one only exists on Android. */
    @Test
    public void testScriptOutput() throws Exception {
        initialize();
        Process process = new ProcessBuilder("sh", mMotd.getAbsolutePath()).redirectErrorStream(true).start();
        String output = new String(ByteStreams.toByteArray(process.getInputStream()), StandardCharsets.UTF_8);
        Assert.assertEquals(output, 0, process.waitFor());

        // The workspace header shows the name and version.
        Assert.assertFalse(output, output.contains("OmaTerm") || output.contains(BuildConfig.OMATERM_VERSION_NAME));
        Assert.assertEquals(
            "Mobile engineering environment\n\n" +
            GREEN + "CLI      " + RESET + " AI runtime\n" +
            GREEN + "Shell    " + RESET + " Local terminal\n" +
            GREEN + "SSH      " + RESET + " Remote engineering\n" +
            GREEN + "Assistant" + RESET + " AI conversations\n" +
            GREEN + "Sessions " + RESET + " Workspace management\n\n" +
            "Powered by Termux\n\n", output);

        for (String line : output.split("\n")) {
            // Every line that sets a format also resets it.
            if (line.contains("\033["))
                Assert.assertTrue(line, line.lastIndexOf(RESET) == line.lastIndexOf("\033["));
            String text = line.replaceAll("\033\\[[0-9]+m", "");
            Assert.assertTrue(text, text.length() <= 30);
        }
    }

}
