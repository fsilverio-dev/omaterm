package com.termux.app.terminal;

import android.content.Context;

import com.termux.app.terminal.LauncherSettings.LaunchMode;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
public class LauncherSettingsTest {

    private static final String CONFIG = "Host omarchy\n    HostName 192.0.2.1\n";

    @Rule
    public final TemporaryFolder mRoot = new TemporaryFolder();

    private final Context mContext = RuntimeEnvironment.getApplication();
    private File mSshConfig;
    private LauncherSettings mSettings;

    @Before
    public void setUp() {
        mSshConfig = new File(mRoot.getRoot(), "config");
        mSettings = load();
    }

    private LauncherSettings load() {
        return new LauncherSettings(mContext, mSshConfig);
    }

    private static SshDestination host(String host) {
        SshDestination destination = SshDestination.parse(host);
        Assert.assertNotNull(host, destination);
        return destination;
    }

    private void writeSshConfig() throws Exception {
        Files.write(mSshConfig.toPath(), CONFIG.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void testLaunchModeIsPersisted() {
        Assert.assertEquals(LaunchMode.ASK, mSettings.getLaunchMode());
        for (LaunchMode mode : LaunchMode.values()) {
            mSettings.setLaunchMode(mode);
            Assert.assertEquals(mode, load().getLaunchMode());
        }
    }

    @Test
    public void testUnknownLaunchModeAsks() {
        Assert.assertEquals(LaunchMode.ASK, LaunchMode.of(null));
        Assert.assertEquals(LaunchMode.ASK, LaunchMode.of("other"));
    }

    @Test
    public void testLocalExecutablePrecedence() {
        String defaultPath = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/watts-cli";
        Assert.assertEquals(defaultPath, mSettings.resolveLocalExecutable(null).getPath());
        Assert.assertEquals(defaultPath, mSettings.resolveLocalExecutable("  ").getPath());

        String propertyPath = TermuxConstants.TERMUX_HOME_DIR_PATH + "/bin/w";
        Assert.assertEquals(propertyPath, mSettings.resolveLocalExecutable(" ~/bin/w ").getPath());

        Assert.assertTrue(mSettings.setLocalExecutable(" $PREFIX/opt/watts "));
        Assert.assertEquals(TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/opt/watts",
            load().resolveLocalExecutable("~/bin/w").getPath());

        // Removing the setting restores the property.
        Assert.assertTrue(mSettings.setLocalExecutable(""));
        Assert.assertNull(mSettings.getLocalExecutable());
        Assert.assertEquals(propertyPath, mSettings.resolveLocalExecutable("~/bin/w").getPath());
    }

    @Test
    public void testInvalidLocalExecutableIsRejected() {
        Assert.assertTrue(mSettings.setLocalExecutable("/opt/watts"));
        for (String path : new String[]{"watts", "bin/watts", "~", "$HOME/watts", "/opt/", "/opt/wa\ntts"}) {
            Assert.assertFalse(path, mSettings.setLocalExecutable(path));
            Assert.assertEquals("/opt/watts", mSettings.getLocalExecutable());
        }
        // A relative path from the properties file is not run either.
        Assert.assertTrue(mSettings.setLocalExecutable(null));
        Assert.assertFalse(WattsCommand.isRunnable(mSettings.resolveLocalExecutable("watts")));
    }

    @Test
    public void testRemoteExecutable() {
        Assert.assertEquals("watts-cli", mSettings.getRemoteExecutable());
        Assert.assertTrue(mSettings.setRemoteExecutable(" ~/.local/bin/watts "));
        Assert.assertEquals("~/.local/bin/watts", load().getRemoteExecutable());

        Assert.assertFalse(mSettings.setRemoteExecutable("watts; id"));
        Assert.assertEquals("~/.local/bin/watts", mSettings.getRemoteExecutable());

        Assert.assertTrue(mSettings.setRemoteExecutable(""));
        Assert.assertEquals("watts-cli", mSettings.getRemoteExecutable());
    }

    @Test
    public void testCustomExecutablesAreKept() {
        // The previous default is a custom executable if it was set.
        mContext.getSharedPreferences(LauncherSettings.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putString("watts_remote_executable", "watts")
            .putString("watts_local_executable", "$PREFIX/bin/watts")
            .commit();

        Assert.assertEquals("watts", load().getRemoteExecutable());
        Assert.assertEquals(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/watts",
            load().resolveLocalExecutable(null).getPath());
    }

    @Test
    public void testConfirmingTheDefaultIsNotACustomExecutable() {
        Assert.assertTrue(mSettings.setRemoteExecutable(LauncherSettings.DEFAULT_REMOTE_EXECUTABLE));
        Assert.assertFalse(mContext.getSharedPreferences(LauncherSettings.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .contains("watts_remote_executable"));
    }

    @Test
    public void testRemoteHostIsNotSetByDefault() {
        Assert.assertNull(mSettings.getRemoteHost());

        mSettings.setRemoteHost(host("me@workstation:2222"));
        Assert.assertEquals("me@workstation:2222", String.valueOf(load().getRemoteHost()));

        mSettings.setRemoteHost(null);
        Assert.assertNull(load().getRemoteHost());
    }

    @Test
    public void testHosts() throws Exception {
        Assert.assertEquals(Collections.emptyList(), mSettings.getHosts());

        writeSshConfig();
        mSettings.addSavedHost(host("me@laptop"));
        mSettings.addSavedHost(host("omarchy"));
        mSettings.addSavedHost(host("me@laptop"));

        Assert.assertEquals(Collections.singletonList("omarchy"), mSettings.getConfigHosts());
        Assert.assertEquals(Arrays.asList("me@laptop", "omarchy"), load().getSavedHosts());
        Assert.assertEquals(Arrays.asList("omarchy", "me@laptop"), mSettings.getHosts());

        mSettings.replaceSavedHost("me@laptop", host("me@laptop:2222"));
        mSettings.removeSavedHost("omarchy");
        mSettings.removeSavedHost("missing");
        mSettings.replaceSavedHost("missing", host("other"));
        Assert.assertEquals(Collections.singletonList("me@laptop:2222"), mSettings.getSavedHosts());

        // The ssh config belongs to the user.
        Assert.assertEquals(CONFIG, new String(Files.readAllBytes(mSshConfig.toPath()), StandardCharsets.UTF_8));
        Assert.assertEquals(Collections.singletonList("omarchy"), mSettings.getConfigHosts());

        mSettings.removeSavedHost("me@laptop:2222");
        Assert.assertEquals(Collections.emptyList(), load().getSavedHosts());
    }

    @Test
    public void testRemoteHostFollowsSavedHost() throws Exception {
        mSettings.addSavedHost(host("laptop"));
        mSettings.setRemoteHost(host("laptop"));

        mSettings.replaceSavedHost("laptop", host("me@laptop"));
        Assert.assertEquals("me@laptop", String.valueOf(mSettings.getRemoteHost()));

        mSettings.removeSavedHost("me@laptop");
        Assert.assertNull(mSettings.getRemoteHost());

        // Still available from the ssh config.
        writeSshConfig();
        mSettings.addSavedHost(host("omarchy"));
        mSettings.setRemoteHost(host("omarchy"));
        mSettings.removeSavedHost("omarchy");
        Assert.assertEquals("omarchy", String.valueOf(mSettings.getRemoteHost()));
    }

    @Test
    public void testRememberedHostsAreIndependent() {
        Assert.assertNull(mSettings.getDefaultSshHost());
        mSettings.addSavedHost(host("me@laptop:2222"));
        mSettings.addSavedHost(host("workstation"));

        mSettings.setDefaultSshHost(host("me@laptop:2222"));
        Assert.assertNull(mSettings.getRemoteHost());
        mSettings.setRemoteHost(host("workstation"));
        Assert.assertEquals("me@laptop:2222", String.valueOf(load().getDefaultSshHost()));
        Assert.assertEquals("workstation", String.valueOf(load().getRemoteHost()));

        // Only the one that uses the host follows a change.
        mSettings.replaceSavedHost("me@laptop:2222", host("you@laptop"));
        Assert.assertEquals("you@laptop", String.valueOf(mSettings.getDefaultSshHost()));
        Assert.assertEquals("workstation", String.valueOf(mSettings.getRemoteHost()));

        mSettings.removeSavedHost("you@laptop");
        Assert.assertNull(mSettings.getDefaultSshHost());
        Assert.assertEquals("workstation", String.valueOf(mSettings.getRemoteHost()));

        // It was cleared, and must not come back with the host.
        mSettings.addSavedHost(host("you@laptop"));
        Assert.assertNull(mSettings.getDefaultSshHost());
    }

    @Test
    public void testDefaultSshHostFromConfig() throws Exception {
        writeSshConfig();
        mSettings.setDefaultSshHost(host("omarchy"));
        Assert.assertEquals("omarchy", String.valueOf(mSettings.getDefaultSshHost()));

        // Removed from the config by the user.
        Files.delete(mSshConfig.toPath());
        Assert.assertNull(mSettings.getDefaultSshHost());
    }

    @Test
    public void testSaveHostIfUnknown() throws Exception {
        writeSshConfig();
        mSettings.saveHostIfUnknown(host("omarchy"));
        mSettings.saveHostIfUnknown(host("me@laptop"));
        mSettings.saveHostIfUnknown(host("me@laptop"));
        Assert.assertEquals(Collections.singletonList("me@laptop"), load().getSavedHosts());
    }

}
