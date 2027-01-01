package com.termux.app.fragments.settings;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceViewHolder;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.NavigationAction;
import com.termux.app.terminal.NavigationSettings;
import com.termux.app.terminal.NavigationSettings.Menu;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** Checks showing, hiding, moving and restoring actions in Settings > Navigation. */
@RunWith(RobolectricTestRunner.class)
public class NavigationPreferencesTest {

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final NavigationSettings mSettings = new NavigationSettings(mContext);
    private SettingsActivity mActivity;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        click("navigation");
    }

    private Preference find(String key) {
        PreferenceFragmentCompat page = (PreferenceFragmentCompat) mActivity.getSupportFragmentManager()
            .findFragmentById(R.id.settings);
        Assert.assertNotNull(page);
        Preference preference = page.findPreference(key);
        Assert.assertNotNull(key, preference);
        return preference;
    }

    private NavigationPreference find(Menu menu, NavigationAction action) {
        return (NavigationPreference) find(NavigationPreferencesFragment.getKey(menu, action));
    }

    private void click(String key) {
        find(key).performClick();
        ShadowLooper.idleMainLooper();
    }

    private void click(Menu menu, NavigationAction action) {
        click(NavigationPreferencesFragment.getKey(menu, action));
    }

    /** Create the row like the list does. */
    private View bind(NavigationPreference preference) {
        LayoutInflater inflater = LayoutInflater.from(preference.getContext());
        View view = inflater.inflate(preference.getLayoutResource(), new FrameLayout(mActivity), false);
        inflater.inflate(preference.getWidgetLayoutResource(), (ViewGroup) view.findViewById(android.R.id.widget_frame));
        preference.onBindViewHolder(PreferenceViewHolder.createInstanceForTests(view));
        return view;
    }

    private static void assertLockedLast(Preference preference) {
        Assert.assertFalse(preference.isSelectable());
        PreferenceGroup group = preference.getParent();
        Assert.assertNotNull(group);
        Assert.assertSame(preference, group.getPreference(group.getPreferenceCount() - 1));
    }

    @Test
    public void testLockedEntries() {
        assertLockedLast(find(NavigationPreferencesFragment.KEY_LOCKED_MORE));
        assertLockedLast(find(NavigationPreferencesFragment.KEY_LOCKED_SETTINGS));

        click(Menu.MORE, NavigationAction.HELP);
        assertLockedLast(find(NavigationPreferencesFragment.KEY_LOCKED_MORE));
        assertLockedLast(find(NavigationPreferencesFragment.KEY_LOCKED_SETTINGS));
    }

    @Test
    public void testToggle() {
        Assert.assertFalse(find(Menu.MORE, NavigationAction.HELP).isChecked());
        click(Menu.MORE, NavigationAction.HELP);
        Assert.assertTrue(find(Menu.MORE, NavigationAction.HELP).isChecked());
        Assert.assertTrue(mSettings.getVisibleActions(Menu.MORE).contains(NavigationAction.HELP));

        click(Menu.MORE, NavigationAction.HELP);
        Assert.assertFalse(mSettings.getVisibleActions(Menu.MORE).contains(NavigationAction.HELP));
        Assert.assertTrue(mSettings.isDefault());
    }

    @Test
    public void testEnterPreferenceIsOnlyInMore() {
        PreferenceFragmentCompat page = (PreferenceFragmentCompat) mActivity.getSupportFragmentManager()
            .findFragmentById(R.id.settings);
        Assert.assertNotNull(page);
        Assert.assertNull(page.findPreference(NavigationPreferencesFragment.getKey(Menu.SHORTCUT_BAR,
            NavigationAction.ENTER)));
        Assert.assertTrue(find(Menu.MORE, NavigationAction.ENTER).isChecked());

        click(Menu.MORE, NavigationAction.ENTER);
        Assert.assertFalse(find(Menu.MORE, NavigationAction.ENTER).isChecked());
        Assert.assertFalse(mSettings.getVisibleActions(Menu.MORE).contains(NavigationAction.ENTER));
        click(Menu.MORE, NavigationAction.ENTER);
        Assert.assertTrue(find(Menu.MORE, NavigationAction.ENTER).isChecked());
        Assert.assertTrue(mSettings.isDefault());
    }

    @Test
    public void testFifthShortcut() {
        Assert.assertTrue(find(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT).isChecked());
        click(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT);
        Assert.assertFalse(find(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT).isChecked());
        click(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT);
        Assert.assertTrue(find(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT).isChecked());
        Assert.assertFalse("Already in the bar", find(Menu.MORE, NavigationAction.CHATGPT).isSelectable());
        Assert.assertFalse(find(Menu.MORE, NavigationAction.CHATGPT).isChecked());
        Assert.assertEquals(5, mSettings.getVisibleActions(Menu.SHORTCUT_BAR).size());
        assertLockedLast(find(NavigationPreferencesFragment.KEY_LOCKED_MORE));

        click(Menu.SHORTCUT_BAR, NavigationAction.SHELL);
        Assert.assertTrue(find(Menu.MORE, NavigationAction.SHELL).isChecked());
        Assert.assertFalse("Would not be accessible", find(Menu.MORE, NavigationAction.SHELL).isSelectable());
    }

    @Test
    public void testMoveButtons() {
        View first = bind(find(Menu.SHORTCUT_BAR, NavigationAction.WATTS));
        Assert.assertFalse(first.findViewById(R.id.navigation_move_up).isEnabled());
        View down = first.findViewById(R.id.navigation_move_down);
        Assert.assertTrue(down.isEnabled());
        Assert.assertEquals("Move CLI down", String.valueOf(down.getContentDescription()));

        down.performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(NavigationAction.SHELL, mSettings.getVisibleActions(Menu.SHORTCUT_BAR).get(0));
        Assert.assertTrue(bind(find(Menu.SHORTCUT_BAR, NavigationAction.WATTS))
            .findViewById(R.id.navigation_move_up).isEnabled());

        // It cannot be hidden while it is not in the bar, but can still be moved.
        click(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT);
        View chatGpt = bind(find(Menu.MORE, NavigationAction.CHATGPT));
        Assert.assertFalse(chatGpt.findViewById(android.R.id.checkbox).isEnabled());
        Assert.assertTrue(chatGpt.findViewById(R.id.navigation_move_up).isEnabled());
    }

    @Test
    public void testRestoreDefaults() {
        Assert.assertFalse(find(NavigationPreferencesFragment.KEY_RESET).isEnabled());
        click(Menu.SHORTCUT_BAR, NavigationAction.SSH);
        click(Menu.MORE, NavigationAction.PASTE);
        Assert.assertTrue(find(NavigationPreferencesFragment.KEY_RESET).isEnabled());

        click(NavigationPreferencesFragment.KEY_RESET);
        Assert.assertTrue(mSettings.isDefault());
        Assert.assertTrue(find(Menu.SHORTCUT_BAR, NavigationAction.SSH).isChecked());
        Assert.assertTrue(find(Menu.MORE, NavigationAction.PASTE).isChecked());
        Assert.assertFalse(find(NavigationPreferencesFragment.KEY_RESET).isEnabled());
    }

}
