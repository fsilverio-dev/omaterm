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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

/** Tests the removal of the header after "clear" that earlier versions created. */
@RunWith(RobolectricTestRunner.class)
public class OmaTermShellIntegrationTest {

    @Rule
    public final TemporaryFolder mRoot = new TemporaryFolder();

    private final Context mContext = RuntimeEnvironment.getApplication();
    private File mScript;

    @Before
    public void setUp() throws Exception {
        mScript = new File(mRoot.newFolder("profile.d"), "omaterm.sh");
    }

    private void write(String content) throws Exception {
        Files.write(mScript.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private void initialize() {
        OmaTermShellIntegration.initialize(mContext, mScript);
    }

    private String getStockScript(String version) throws Exception {
        String script = new String(OmaTermMotd.getScript(mContext, R.raw.omaterm_clear), StandardCharsets.UTF_8);
        return script.replace("'" + BuildConfig.OMATERM_VERSION_NAME + "'", "'" + version + "'");
    }

    private void setStoredScript(String script) {
        Assert.assertTrue(mContext.getSharedPreferences(OmaTermMotd.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putString(OmaTermShellIntegration.KEY_CLEAR_SCRIPT, script).commit());
    }

    @Test
    public void testNothingIsCreated() {
        initialize();
        Assert.assertFalse(mScript.exists());
    }

    @Test
    public void testStockFileOfAnyVersionIsRemoved() throws Exception {
        for (String version : new String[]{"0.4.0", "0.5.0", "0.5.1", BuildConfig.OMATERM_VERSION_NAME}) {
            // Also if the stored content is a newer one than that of the file.
            setStoredScript(getStockScript(BuildConfig.OMATERM_VERSION_NAME));
            write(getStockScript(version));
            initialize();
            Assert.assertFalse(version, mScript.exists());
        }
    }

    @Test
    public void testFileAsStoredIsRemoved() throws Exception {
        setStoredScript("# as created\n");
        write("# as created\n");
        initialize();
        Assert.assertFalse(mScript.exists());
    }

    @Test
    public void testModifiedFileIsKept() throws Exception {
        String stock = getStockScript("0.4.0");
        setStoredScript(stock);
        for (String content : new String[]{stock + "echo mine\n", stock.replace("32m", "35m"), "# custom\n", ""}) {
            write(content);
            initialize();
            Assert.assertEquals(content, new String(Files.readAllBytes(mScript.toPath()), StandardCharsets.UTF_8));
        }
    }

    @Test
    public void testSymlinkIsKept() throws Exception {
        Path target = mRoot.newFile("dotfile.sh").toPath();
        Files.write(target, getStockScript("0.4.0").getBytes(StandardCharsets.UTF_8));
        Files.createSymbolicLink(mScript.toPath(), target);
        initialize();
        Assert.assertEquals(target, Files.readSymbolicLink(mScript.toPath()));
        Assert.assertTrue(Files.exists(target));
    }

    /** No package or bootstrap provides the file, so removing it cannot damage the installation. */
    @Test
    public void testBundledBootstrapHasNoSuchFile() throws Exception {
        // Downloaded by the build. Gradle runs unit tests in the module directory.
        try (ZipFile bootstrap = new ZipFile("src/main/cpp/bootstrap-x86_64.zip")) {
            Assert.assertNull(bootstrap.getEntry("etc/profile.d/omaterm.sh"));
            try (InputStream in = bootstrap.getInputStream(bootstrap.getEntry("etc/profile"))) {
                Assert.assertFalse(new String(ByteStreams.toByteArray(in), StandardCharsets.UTF_8).contains("OmaTerm"));
            }
        }
    }

}
