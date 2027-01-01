package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.LauncherSettings.LaunchMode;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class WattsDialogsTest {

    private final List<String> mSelections = new ArrayList<>();
    private Activity mActivity;
    private File mExecutable;
    @Rule public final TemporaryFolder mFiles = new TemporaryFolder();

    @Before
    public void setUp() throws IOException {
        mExecutable = mFiles.newFile("watts-cli");
        Assert.assertTrue(mExecutable.setExecutable(true));
        mActivity = Robolectric.buildActivity(Activity.class).setup().get();
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
    }

    private AlertDialog showChooser() {
        return showChooser(true);
    }

    private AlertDialog showChooser(boolean localAvailable) {
        CliProfile remote = new CliProfile(CliProfile.WATTS, "WATTS", LaunchMode.CLOUD, "watts-cli",
            Collections.emptyList(), "", null);
        CliProfile local = new CliProfile(CliProfile.WATTS, "WATTS", LaunchMode.LOCAL,
            localAvailable ? mExecutable.getPath() : "/missing/watts-cli", Collections.emptyList(), "", null);
        CliDialogs.showProfiles(mActivity, Arrays.asList(remote, local), false,
            (profile, remember) -> mSelections.add(profile.mode + " " + remember));
        return getDialog();
    }

    private static AlertDialog getDialog() {
        ShadowLooper.idleMainLooper();
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotNull(dialog);
        Assert.assertTrue(dialog.isShowing());
        return dialog;
    }

    private static void click(AlertDialog dialog, int button) {
        dialog.getButton(button).performClick();
        ShadowLooper.idleMainLooper();
    }

    private void assertSettingsOpened() {
        Intent intent = Shadows.shadowOf(mActivity).getNextStartedActivity();
        Assert.assertNotNull(intent);
        Assert.assertNotNull(intent.getComponent());
        Assert.assertEquals(SettingsActivity.class.getName(), intent.getComponent().getClassName());
    }

    @Test
    public void testChooserContent() {
        AlertDialog dialog = showChooser();
        TextView cloud = dialog.findViewById(R.id.watts_launcher_cloud_summary);
        TextView local = dialog.findViewById(R.id.watts_launcher_local_summary);
        Assert.assertEquals(mActivity.getString(R.string.msg_watts_cloud_no_host), cloud.getText().toString());
        Assert.assertEquals(mActivity.getString(R.string.msg_watts_local), local.getText().toString());
        Assert.assertEquals(0xff9da9a0, cloud.getCurrentTextColor());

        CheckBox remember = dialog.findViewById(R.id.watts_launcher_remember);
        Assert.assertFalse("Remembering is optional", remember.isChecked());

        ImageView icon = new ImageView(mActivity);
        icon.setImageResource(R.drawable.ic_watts_cloud);
        Assert.assertNotNull(icon.getDrawable());
        icon.setImageResource(R.drawable.ic_watts_local);
        Assert.assertNotNull(icon.getDrawable());
    }

    @Test
    public void testSelectWithoutRemembering() {
        AlertDialog dialog = showChooser();
        dialog.findViewById(R.id.watts_launcher_cloud).performClick();
        Assert.assertEquals(Collections.singletonList(LaunchMode.CLOUD + " false"), mSelections);
        Assert.assertFalse(dialog.isShowing());
    }

    @Test
    public void testSelectAndRemember() {
        AlertDialog dialog = showChooser();
        ((CheckBox) dialog.findViewById(R.id.watts_launcher_remember)).setChecked(true);
        dialog.findViewById(R.id.watts_launcher_local).performClick();
        Assert.assertEquals(Collections.singletonList(LaunchMode.LOCAL + " true"), mSelections);
    }

    @Test
    public void testCancelAndSettingsSelectNothing() {
        click(showChooser(), DialogInterface.BUTTON_NEGATIVE);
        Assert.assertNull(Shadows.shadowOf(mActivity).getNextStartedActivity());

        click(showChooser(), DialogInterface.BUTTON_NEUTRAL);
        assertSettingsOpened();
        Assert.assertEquals(Collections.emptyList(), mSelections);
    }

    @Test
    public void testUnavailableLocalCannotLaunchAndSettingsRemainAccessible() {
        AlertDialog dialog = showChooser(false);
        Assert.assertFalse(dialog.findViewById(R.id.watts_launcher_local).isEnabled());
        dialog.findViewById(R.id.watts_launcher_local).performClick();
        Assert.assertTrue(mSelections.isEmpty());
        Assert.assertTrue(dialog.isShowing());
        click(dialog, DialogInterface.BUTTON_NEUTRAL);
        assertSettingsOpened();
    }

    @Test
    public void testLocalUnavailable() {
        AtomicInteger shells = new AtomicInteger();
        CliDialogs.showLocalUnavailable(mActivity, new File("/missing/watts"), shells::incrementAndGet);
        AlertDialog dialog = getDialog();
        String message = ((TextView) dialog.findViewById(android.R.id.message)).getText().toString();
        Assert.assertTrue(message, message.contains("/missing/watts"));
        Assert.assertTrue(message, message.contains("watts-cli-path"));

        click(dialog, DialogInterface.BUTTON_POSITIVE);
        Assert.assertEquals(1, shells.get());
    }

}
