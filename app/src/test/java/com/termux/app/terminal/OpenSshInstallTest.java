package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;

import com.termux.R;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class OpenSshInstallTest {

    @Rule
    public final TemporaryFolder mBin = new TemporaryFolder();

    private Activity mActivity;
    private File mSsh;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(Activity.class).setup().get();
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        mSsh = new File(mBin.getRoot(), "ssh");
    }

    private void createPkg() throws Exception {
        Assert.assertTrue(mBin.newFile("pkg").setExecutable(true));
    }

    @Test
    public void testNoCommandWithoutPkg() {
        Assert.assertNull(OpenSshInstall.getCommand(mSsh));
    }

    @Test
    public void testInstallOrReinstall() throws Exception {
        createPkg();
        Assert.assertArrayEquals(new String[]{"install", "openssh"}, OpenSshInstall.getCommand(mSsh).getArguments());

        // Present, but cannot be run.
        Assert.assertTrue(mSsh.createNewFile());
        Assert.assertArrayEquals(new String[]{"reinstall", "openssh"}, OpenSshInstall.getCommand(mSsh).getArguments());
    }

    @Test
    public void testRunsOnlyAfterConfirmation() throws Exception {
        createPkg();
        List<WattsCommand> commands = new ArrayList<>();
        OpenSshInstall.offer(mActivity, mSsh, commands::add);
        ShadowLooper.idleMainLooper();
        Assert.assertTrue(commands.isEmpty());

        ((AlertDialog) ShadowAlertDialog.getLatestAlertDialog()).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(1, commands.size());
    }

}
