package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.fragments.settings.SshPreferencesFragment;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Tests the ssh shortcut and the host picker that it shares with WATTS Cloud. */
@RunWith(RobolectricTestRunner.class)
public class SshLauncherTest {

    @Rule
    public final TemporaryFolder mRoot = new TemporaryFolder();

    private final List<String> mConnections = new ArrayList<>();
    private Activity mActivity;
    private File mSshConfig;
    private LauncherSettings mSettings;
    private SshLauncher mLauncher;
    private SshRecovery mRecovery;

    @Before
    public void setUp() throws Exception {
        mActivity = Robolectric.buildActivity(Activity.class).setup().get();
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        mSshConfig = new File(mRoot.getRoot(), "config");
        mSettings = new LauncherSettings(mActivity, mSshConfig);

        File ssh = mRoot.newFile("ssh");
        Assert.assertTrue(ssh.setExecutable(true));
        // Works, and is checked immediately. SshRecoveryTest covers the rest.
        mRecovery = new SshRecovery(mActivity, ssh,
            executable -> new SshHealth.Result(SshHealth.Status.HEALTHY, ""), Runnable::run, Runnable::run,
            new SshRecovery.Sessions() {
                @Override
                public boolean showRunningInstall() {
                    return false;
                }

                @Override
                public void startInstall(@NonNull WattsCommand command) {
                    Assert.fail("Must not install");
                }
            });
        mLauncher = new SshLauncher(mActivity, mSettings, mRecovery, host -> false, host -> mConnections.add(host.toString()));
    }

    private void save(String host) {
        SshDestination destination = SshDestination.parse(host);
        Assert.assertNotNull(host, destination);
        mSettings.addSavedHost(destination);
    }

    private static AlertDialog getDialog() {
        ShadowLooper.idleMainLooper();
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotNull(dialog);
        Assert.assertTrue(dialog.isShowing());
        return dialog;
    }

    private static View getRow(AlertDialog dialog, int index) {
        return ((ViewGroup) dialog.findViewById(R.id.ssh_hosts_list)).getChildAt(index);
    }

    private static void assertRow(View row, String title, String summary) {
        Assert.assertTrue(row.isClickable());
        Assert.assertEquals(title, ((TextView) row.findViewById(R.id.ssh_host_title)).getText().toString());
        Assert.assertEquals(summary, ((TextView) row.findViewById(R.id.ssh_host_summary)).getText().toString());
    }

    private static CheckBox getRemember(AlertDialog dialog) {
        return dialog.findViewById(R.id.ssh_hosts_remember);
    }

    @Test
    public void testRowsShowConnectionDetails() throws Exception {
        Files.write(mSshConfig.toPath(), "Host omarchy\n".getBytes(StandardCharsets.UTF_8));
        save("me@laptop:2222");
        save("workstation");
        mSettings.setDefaultSshHost(SshDestination.parse("workstation"));

        mLauncher.choose();
        AlertDialog dialog = getDialog();
        assertRow(getRow(dialog, 0), "omarchy", "From ~/.ssh/config");
        assertRow(getRow(dialog, 1), "laptop", "User me · Port 2222");
        assertRow(getRow(dialog, 2), "workstation", "Saved host · Remembered");
        Assert.assertEquals(View.GONE, dialog.findViewById(R.id.ssh_hosts_empty).getVisibility());
    }

    @Test
    public void testSelectWithoutRemembering() {
        save("me@laptop:2222");
        mLauncher.open();
        AlertDialog dialog = getDialog();
        Assert.assertFalse("Remembering is optional", getRemember(dialog).isChecked());

        getRow(dialog, 0).performClick();
        Assert.assertFalse(dialog.isShowing());
        Assert.assertEquals(Collections.singletonList("me@laptop:2222"), mConnections);
        Assert.assertNull(mSettings.getDefaultSshHost());
    }

    private void enterHost(String host) {
        getDialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        AlertDialog input = getDialog();
        EditText text = findEditText(input.getWindow().getDecorView());
        Assert.assertNotNull(text);
        text.setText(host);
        input.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
    }

    private static EditText findEditText(View view) {
        if (view instanceof EditText) return (EditText) view;
        if (!(view instanceof ViewGroup)) return null;
        for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            EditText text = findEditText(((ViewGroup) view).getChildAt(i));
            if (text != null) return text;
        }
        return null;
    }

    @Test
    public void testEnteredHostIsSaved() {
        mLauncher.open();
        enterHost("me@laptop:2222");
        Assert.assertEquals(Collections.singletonList("me@laptop:2222"), mConnections);

        // Another instance, like after a restart.
        LauncherSettings settings = new LauncherSettings(mActivity, mSshConfig);
        Assert.assertEquals(Collections.singletonList("me@laptop:2222"), settings.getSavedHosts());
        Assert.assertNull("Was not selected to be remembered", settings.getDefaultSshHost());

        // It is in the list the next time, and entering it again does not add it twice.
        mLauncher.open();
        assertRow(getRow(getDialog(), 0), "laptop", "User me · Port 2222");
        enterHost("me@laptop:2222");
        Assert.assertEquals(Collections.singletonList("me@laptop:2222"), settings.getSavedHosts());
    }

    @Test
    public void testRememberedHostConnectsDirectly() {
        save("me@laptop:2222");
        save("workstation");
        mLauncher.open();
        AlertDialog dialog = getDialog();
        getRemember(dialog).setChecked(true);
        getRow(dialog, 0).performClick();
        Assert.assertEquals("me@laptop:2222", String.valueOf(mSettings.getDefaultSshHost()));
        Assert.assertNull("WATTS Cloud has its own host", mSettings.getRemoteHost());

        mLauncher.open();
        ShadowLooper.idleMainLooper();
        Assert.assertSame("No other dialog is shown", dialog, ShadowAlertDialog.getLatestAlertDialog());
        Assert.assertFalse(dialog.isShowing());

        // A long press still asks, and does not replace the remembered host by itself.
        mLauncher.choose();
        getRow(getDialog(), 1).performClick();
        Assert.assertEquals(Arrays.asList("me@laptop:2222", "me@laptop:2222", "workstation"), mConnections);
        Assert.assertEquals("me@laptop:2222", String.valueOf(mSettings.getDefaultSshHost()));
    }

    @Test
    public void testRememberedShortcutResumesButPickerCanOpenAnotherSession() {
        save("laptop");
        mSettings.setDefaultSshHost(SshDestination.parse("laptop"));
        List<String> resumed = new ArrayList<>();
        SshLauncher launcher = new SshLauncher(mActivity, mSettings, mRecovery, host -> {
            if (mConnections.isEmpty()) return false;
            resumed.add(host.toString());
            return true;
        }, host -> mConnections.add(host.toString()));

        launcher.open();
        launcher.open();
        launcher.open();
        Assert.assertEquals(Collections.singletonList("laptop"), mConnections);
        Assert.assertEquals(Arrays.asList("laptop", "laptop"), resumed);

        launcher.choose();
        getRow(getDialog(), 0).performClick();
        Assert.assertEquals(Arrays.asList("laptop", "laptop"), mConnections);
        Assert.assertEquals(Arrays.asList("laptop", "laptop"), resumed);
        Assert.assertEquals("laptop", mSettings.getDefaultSshHost().toString());
    }

    @Test
    public void testRemovedHostAsksAgain() {
        save("laptop");
        save("workstation");
        mSettings.setDefaultSshHost(SshDestination.parse("laptop"));
        mSettings.removeSavedHost("laptop");

        mLauncher.open();
        getDialog();
        Assert.assertEquals(Collections.emptyList(), mConnections);
    }

    @Test
    public void testNoHostsAndManageHosts() {
        mLauncher.open();
        AlertDialog dialog = getDialog();
        Assert.assertEquals(View.VISIBLE, dialog.findViewById(R.id.ssh_hosts_empty).getVisibility());

        dialog.getButton(DialogInterface.BUTTON_NEUTRAL).performClick();
        ShadowLooper.idleMainLooper();
        Intent intent = Shadows.shadowOf(mActivity).getNextStartedActivity();
        Assert.assertNotNull(intent);
        Assert.assertNotNull(intent.getComponent());
        Assert.assertEquals(SettingsActivity.class.getName(), intent.getComponent().getClassName());
        Assert.assertTrue(SettingsActivity.createPage(SettingsActivity.PAGE_SSH) instanceof SshPreferencesFragment);
        Assert.assertEquals(Collections.emptyList(), mConnections);
    }

}
