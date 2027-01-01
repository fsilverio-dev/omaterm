package com.termux.app.fragments.settings;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;

import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceDataStore;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.LauncherSettings;
import com.termux.app.terminal.SshDestination;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Checks the entries, navigation and icons of the settings. */
@RunWith(RobolectricTestRunner.class)
public class SettingsNavigationTest {

    private final Context mContext = RuntimeEnvironment.getApplication();

    private SettingsActivity openSettings() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class,
            new Intent(mContext, SettingsActivity.class)).setup().get();
        ShadowLooper.idleMainLooper();
        return activity;
    }

    private static PreferenceFragmentCompat getPage(SettingsActivity activity) {
        Fragment page = activity.getSupportFragmentManager().findFragmentById(R.id.settings);
        Assert.assertTrue(String.valueOf(page), page instanceof PreferenceFragmentCompat);
        return (PreferenceFragmentCompat) page;
    }

    /** All preferences below {@code group}, including categories. */
    private static List<Preference> getPreferences(PreferenceGroup group) {
        List<Preference> preferences = new ArrayList<>();
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference preference = group.getPreference(i);
            preferences.add(preference);
            if (preference instanceof PreferenceGroup)
                preferences.addAll(getPreferences((PreferenceGroup) preference));
        }
        return preferences;
    }

    private static List<Preference> getPreferences(SettingsActivity activity) {
        return getPreferences(getPage(activity).getPreferenceScreen());
    }

    private static PreferenceFragmentCompat click(SettingsActivity activity, Preference preference) {
        preference.performClick();
        ShadowLooper.idleMainLooper();
        return getPage(activity);
    }

    private static void goBack(SettingsActivity activity) {
        Assert.assertTrue(activity.getSupportFragmentManager().popBackStackImmediate());
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void testRootEntries() {
        List<String> keys = new ArrayList<>();
        for (Preference preference : getPreferences(openSettings())) {
            // Plugins are only shown if they are installed.
            if (preference.isVisible()) keys.add(preference.getKey());
            Assert.assertTrue("Does nothing: " + preference.getKey(),
                preference.getFragment() != null || "about".equals(preference.getKey()));
        }
        Assert.assertEquals(Arrays.asList("termux", "themes", "navigation", "watts", "ssh", "chatgpt", "updates",
            "about"), keys);
    }

    @Test
    public void testNavigation() {
        SettingsActivity activity = openSettings();
        for (Preference preference : getPreferences(activity)) {
            if (!preference.isVisible() || preference.getFragment() == null) continue;
            Assert.assertEquals(preference.getFragment(), click(activity, preference).getClass().getName());
            goBack(activity);
            Assert.assertTrue(getPage(activity) instanceof SettingsActivity.RootPreferencesFragment);
        }
    }

    @Test
    public void testTerminalSubpages() {
        SettingsActivity activity = openSettings();
        Preference terminal = getPage(activity).findPreference("termux");
        Assert.assertNotNull(terminal);
        Assert.assertEquals("Terminal", String.valueOf(terminal.getTitle()));
        click(activity, terminal);

        List<Preference> subpages = getPreferences(activity);
        Assert.assertEquals(3, subpages.size());
        for (Preference preference : subpages) {
            Assert.assertEquals(preference.getFragment(), click(activity, preference).getClass().getName());
            goBack(activity);
        }
    }

    @Test
    public void testDebugSettingsUseNewStoreAndKeepSavedValues() {
        SettingsActivity first = openSettings();
        PreferenceFragmentCompat terminal = click(first, getPage(first).findPreference("termux"));
        PreferenceFragmentCompat debugging = click(first, terminal.getPreferenceScreen().getPreference(0));
        PreferenceDataStore firstStore = debugging.getPreferenceManager().getPreferenceDataStore();
        String key = "terminal_view_key_logging_enabled";
        firstStore.putBoolean(key, true);
        first.finish();

        SettingsActivity second = openSettings();
        terminal = click(second, getPage(second).findPreference("termux"));
        debugging = click(second, terminal.getPreferenceScreen().getPreference(0));
        PreferenceDataStore secondStore = debugging.getPreferenceManager().getPreferenceDataStore();
        Assert.assertNotSame(firstStore, secondStore);
        Assert.assertTrue(secondStore.getBoolean(key, false));
        second.finish();
    }

    /** Every row needs an icon or the space of one, since otherwise its title is not aligned with the others. */
    private void assertIcons(String page, List<Preference> preferences) {
        int size = Math.round(22 * mContext.getResources().getDisplayMetrics().density);
        for (Preference preference : preferences) {
            String message = page + ": " + preference.getTitle();
            Drawable icon = preference.getIcon();
            if (icon == null) {
                Assert.assertTrue(message, preference.isIconSpaceReserved());
            } else {
                Assert.assertEquals(message, size, icon.getIntrinsicWidth());
                Assert.assertEquals(message, size, icon.getIntrinsicHeight());
            }
        }
    }

    private void assertAllIcons() {
        LauncherSettings settings = new LauncherSettings(mContext);
        SshDestination host = SshDestination.parse("me@laptop");
        Assert.assertNotNull(host);

        SettingsActivity activity = openSettings();
        List<Preference> root = getPreferences(activity);
        assertIcons("root", root);
        for (Preference preference : root) Assert.assertNotNull(preference.getKey(), preference.getIcon());

        for (String key : new String[]{"termux", "themes", "navigation", "watts", "ssh", "chatgpt", "updates"}) {
            Preference preference = getPage(activity).findPreference(key);
            Assert.assertNotNull(key, preference);
            click(activity, preference);
            assertIcons(key, getPreferences(activity));
            goBack(activity);
        }

        // Without and with saved hosts.
        settings.addSavedHost(host);
        Preference ssh = getPage(activity).findPreference("ssh");
        Assert.assertNotNull(ssh);
        PreferenceGroup savedHosts = click(activity, ssh).findPreference("ssh_saved_hosts");
        Assert.assertNotNull(savedHosts);
        Assert.assertNotNull(savedHosts.getPreference(0).getIcon());
        assertIcons("saved hosts", getPreferences(activity));
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    public void testIconsOnNarrowScreen() {
        assertAllIcons();
    }

    @Test
    @Config(qualifiers = "w411dp-h731dp")
    public void testIconsOnPhone() {
        assertAllIcons();
    }

    /** The icons must follow the theme, so that they do not have to change for a new one. */
    @Test
    public void testIconColorsAreSemantic() throws Exception {
        // Gradle runs unit tests in the module directory.
        File[] files = new File("src/main/res/drawable").listFiles((dir, name) ->
            name.startsWith("ic_pref_") || name.startsWith("ic_action_") || name.startsWith("ic_shortcut_") || name.startsWith("ic_watts_"));
        Assert.assertNotNull(files);
        Assert.assertTrue(files.length > 0);

        for (File file : files) {
            String xml = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            Assert.assertTrue(file.getName(), xml.contains("\"?attr/omatermColorAction\""));
            Assert.assertFalse(file.getName(), xml.contains("@color/"));
            Assert.assertFalse(file.getName(), xml.contains("\"#"));
        }
    }

}
