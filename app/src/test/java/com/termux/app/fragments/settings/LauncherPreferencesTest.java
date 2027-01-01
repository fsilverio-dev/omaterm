package com.termux.app.fragments.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;

import androidx.fragment.app.Fragment;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.LauncherSettings;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.app.terminal.SshDestination;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
public class LauncherPreferencesTest {

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final LauncherSettings mSettings = new LauncherSettings(mContext);

    private SettingsActivity openWattsActivity() {
        Intent intent = SettingsActivity.newInstance(mContext, SettingsActivity.PAGE_WATTS);
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class, intent).setup().get();
        ShadowLooper.idleMainLooper();
        return activity;
    }

    private WattsPreferencesFragment openWatts() {
        Fragment page = openWattsActivity().getSupportFragmentManager().findFragmentById(R.id.settings);
        Assert.assertTrue(page instanceof WattsPreferencesFragment);
        return (WattsPreferencesFragment) page;
    }

    private static <T extends Preference> T find(PreferenceFragmentCompat fragment, String key) {
        T preference = fragment.findPreference(key);
        Assert.assertNotNull(key, preference);
        return preference;
    }

    @Test
    public void testUnknownPageOpensRoot() {
        // The activity is exported, so the intent must not be able to choose a class.
        for (String page : new String[]{null, "", SshPreferencesFragment.class.getName()})
            Assert.assertTrue(page, SettingsActivity.createPage(page) instanceof SettingsActivity.RootPreferencesFragment);
    }

    @Test
    public void testLaunchModeAndReset() {
        WattsPreferencesFragment fragment = openWatts();
        ListPreference mode = find(fragment, WattsPreferencesFragment.KEY_LAUNCH_MODE);
        Assert.assertEquals("ask", mode.getValue());
        for (CharSequence value : mode.getEntryValues())
            Assert.assertEquals(value.toString(), LaunchMode.of(value.toString()).getValue());
        Assert.assertEquals(LaunchMode.values().length, mode.getEntryValues().length);

        mode.setValue("cloud");
        Assert.assertEquals(LaunchMode.CLOUD, mSettings.getLaunchMode());

        find(fragment, WattsPreferencesFragment.KEY_RESET_LAUNCH_MODE).performClick();
        Assert.assertEquals(LaunchMode.ASK, mSettings.getLaunchMode());
        Assert.assertEquals("ask", mode.getValue());
    }

    @Test
    public void testExecutables() {
        WattsPreferencesFragment fragment = openWatts();
        EditTextPreference remote = find(fragment, WattsPreferencesFragment.KEY_REMOTE_EXECUTABLE);
        Assert.assertEquals("watts-cli", String.valueOf(remote.getSummary()));

        remote.callChangeListener("watts; id");
        Assert.assertEquals("watts-cli", mSettings.getRemoteExecutable());
        remote.callChangeListener(" /usr/bin/watts ");
        Assert.assertEquals("/usr/bin/watts", mSettings.getRemoteExecutable());
        Assert.assertEquals("/usr/bin/watts", remote.getText());

        EditTextPreference local = find(fragment, WattsPreferencesFragment.KEY_LOCAL_EXECUTABLE);
        local.callChangeListener("watts");
        Assert.assertNull(mSettings.getLocalExecutable());
        local.callChangeListener("~/bin/watts");
        Assert.assertEquals("~/bin/watts", mSettings.getLocalExecutable());
        local.callChangeListener("");
        Assert.assertNull(mSettings.getLocalExecutable());
    }

    @Test
    public void testRemoteHost() {
        ListPreference host = find(openWatts(), WattsPreferencesFragment.KEY_REMOTE_HOST);
        Assert.assertEquals("", host.getValue());
        Assert.assertNull(mSettings.getRemoteHost());

        host.setValue("workstation");
        Assert.assertEquals("workstation", String.valueOf(mSettings.getRemoteHost()));
        Assert.assertEquals("workstation", String.valueOf(host.getSummary()));

        host.setValue("");
        Assert.assertNull(mSettings.getRemoteHost());
    }

    /** Opening and recreating the pages fills their preferences, which must not change what is stored. */
    @Test
    public void testStoredHostsSurviveTheSettings() {
        SshDestination laptop = SshDestination.parse("me@laptop:2222");
        SshDestination workstation = SshDestination.parse("workstation");
        Assert.assertNotNull(laptop);
        Assert.assertNotNull(workstation);
        mSettings.addSavedHost(laptop);
        mSettings.setDefaultSshHost(laptop);
        mSettings.setRemoteHost(workstation);
        mSettings.setLaunchMode(LaunchMode.CLOUD);

        for (String page : new String[]{SettingsActivity.PAGE_WATTS, SettingsActivity.PAGE_SSH}) {
            Robolectric.buildActivity(SettingsActivity.class, SettingsActivity.newInstance(mContext, page))
                .setup().recreate().pause().stop().destroy();
            ShadowLooper.idleMainLooper();

            LauncherSettings settings = new LauncherSettings(mContext);
            Assert.assertEquals(page, "me@laptop:2222", String.valueOf(settings.getDefaultSshHost()));
            Assert.assertEquals(page, "workstation", String.valueOf(settings.getRemoteHost()));
            Assert.assertEquals(page, LaunchMode.CLOUD, settings.getLaunchMode());
            Assert.assertEquals(page, Arrays.asList("me@laptop:2222"), settings.getSavedHosts());
        }
    }

    @Test
    public void testCliSettingsAddEditAndDeleteCustomProfile() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class,
            SettingsActivity.newInstance(mContext, SettingsActivity.PAGE_CLI)).setup().get();
        ShadowLooper.idleMainLooper();
        CliPreferencesFragment fragment =
            (CliPreferencesFragment) activity.getSupportFragmentManager().findFragmentById(R.id.settings);
        Assert.assertEquals("Codex", find(fragment, "codex:cloud").getTitle());
        Assert.assertEquals("Claude Code", find(fragment, "claude:cloud").getTitle());
        find(fragment, "cli_add_profile").performClick();
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        ViewGroup form = (ViewGroup) ((ScrollView) dialog.findViewById(R.id.cli_profile_editor)).getChildAt(0);
        ((EditText) form.getChildAt(1)).setText("Custom CLI");
        ((EditText) form.getChildAt(5)).setText("/opt/my tool");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();

        String key = mSettings.getProfiles().get(4).id + ":cloud";
        find(fragment, key).performClick();
        dialog = ShadowAlertDialog.getLatestAlertDialog();
        form = (ViewGroup) ((ScrollView) dialog.findViewById(R.id.cli_profile_editor)).getChildAt(0);
        ((EditText) form.getChildAt(1)).setText("Renamed CLI");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Assert.assertEquals("Renamed CLI", find(fragment, key).getTitle());

        find(fragment, key).performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        ShadowLooper.idleMainLooper();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertNull(fragment.findPreference(key));
        Assert.assertEquals(4, mSettings.getProfiles().size());
    }

    @Test
    public void testDefaultSshHost() {
        SshDestination laptop = SshDestination.parse("me@laptop:2222");
        Assert.assertNotNull(laptop);
        mSettings.addSavedHost(laptop);

        SshPreferencesFragment fragment = new SshPreferencesFragment();
        openWattsActivity().getSupportFragmentManager().beginTransaction().replace(R.id.settings, fragment).commitNow();
        ListPreference host = find(fragment, SshPreferencesFragment.KEY_DEFAULT_HOST);
        Assert.assertEquals("", host.getValue());
        Assert.assertTrue(Arrays.asList(host.getEntryValues()).contains("me@laptop:2222"));

        Assert.assertTrue(host.callChangeListener("me@laptop:2222"));
        Assert.assertEquals("me@laptop:2222", String.valueOf(mSettings.getDefaultSshHost()));
        Assert.assertNull("WATTS Cloud has its own host", mSettings.getRemoteHost());

        Assert.assertTrue(host.callChangeListener(""));
        Assert.assertNull(mSettings.getDefaultSshHost());
    }

    @Test
    public void testSavedSshHosts() {
        SshDestination host = SshDestination.parse("me@laptop");
        Assert.assertNotNull(host);
        mSettings.addSavedHost(host);

        SettingsActivity activity = openWattsActivity();
        SshPreferencesFragment fragment = new SshPreferencesFragment();
        activity.getSupportFragmentManager().beginTransaction().replace(R.id.settings, fragment).commitNow();

        PreferenceCategory saved = find(fragment, "ssh_saved_hosts");
        Assert.assertEquals(1, saved.getPreferenceCount());
        Assert.assertEquals("me@laptop", String.valueOf(saved.getPreference(0).getTitle()));
        Assert.assertTrue(saved.getPreference(0).isSelectable());

        PreferenceCategory config = find(fragment, "ssh_config_hosts");
        for (int i = 0; i < config.getPreferenceCount(); i++)
            Assert.assertFalse(config.getPreference(i).isSelectable());
    }

}
