package com.termux.app.terminal;

import android.content.Context;
import android.content.SharedPreferences;

import com.termux.R;
import com.termux.app.terminal.NavigationSettings.Item;
import com.termux.app.terminal.NavigationSettings.Menu;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks the defaults, changes, persistence and recovery of the navigation configuration. */
@RunWith(RobolectricTestRunner.class)
public class NavigationSettingsTest {

    private static final List<NavigationAction> DEFAULT_BAR = Arrays.asList(NavigationAction.WATTS,
        NavigationAction.SHELL, NavigationAction.SSH, NavigationAction.CHATGPT, NavigationAction.SESSIONS);
    private static final List<NavigationAction> DEFAULT_MORE = Arrays.asList(NavigationAction.RENAME_SESSION,
        NavigationAction.RECOVERY_SESSION, NavigationAction.EXTRA_KEYS, NavigationAction.KEYBOARD,
        NavigationAction.COPY_TRANSCRIPT, NavigationAction.PASTE, NavigationAction.ENTER, NavigationAction.TAB, NavigationAction.CLEAR,
        NavigationAction.SETTINGS);

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final NavigationSettings mSettings = new NavigationSettings(mContext);

    private SharedPreferences getPreferences() {
        return mContext.getSharedPreferences(NavigationSettings.PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    private void store(Menu menu, String value) {
        getPreferences().edit().putString(menu.getKey(), value).commit();
    }

    private List<NavigationAction> getBar() {
        return mSettings.getVisibleActions(Menu.SHORTCUT_BAR);
    }

    private List<NavigationAction> getMore() {
        return mSettings.getVisibleActions(Menu.MORE);
    }

    private void assertDefaults(String message) {
        Assert.assertEquals(message, DEFAULT_BAR, getBar());
        Assert.assertEquals(message, DEFAULT_MORE, getMore());
        Assert.assertTrue(message, mSettings.isDefault());
    }

    @Test
    public void testIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (NavigationAction action : NavigationAction.values()) {
            Assert.assertTrue(action.getId(), ids.add(action.getId()));
            Assert.assertTrue(action.getId(), action.getId().matches("[a-z_]+"));
            Assert.assertSame(action, NavigationAction.of(action.getId()));
        }
        Assert.assertNull(NavigationAction.of(null));
        Assert.assertNull(NavigationAction.of("removed_action"));
    }

    /** The labels can change, but the ids are stored in the configurations of users. */
    @Test
    public void testLabelsAndStableIds() {
        Assert.assertEquals("CLI", mContext.getString(NavigationAction.WATTS.getTitle()));
        Assert.assertEquals("watts", NavigationAction.WATTS.getId());
        Assert.assertEquals(R.drawable.ic_shortcut_watts, NavigationAction.WATTS.getIcon());

        Assert.assertEquals("Assistant", mContext.getString(NavigationAction.CHATGPT.getTitle()));
        Assert.assertEquals("chatgpt", NavigationAction.CHATGPT.getId());
        Assert.assertEquals(R.drawable.ic_shortcut_chatgpt, NavigationAction.CHATGPT.getIcon());

        Assert.assertEquals("Shell", mContext.getString(NavigationAction.SHELL.getTitle()));
        Assert.assertEquals("shell", NavigationAction.SHELL.getId());
        Assert.assertEquals(R.drawable.ic_shortcut_shell, NavigationAction.SHELL.getIcon());

        Assert.assertEquals("ssh", NavigationAction.SSH.getId());
        Assert.assertEquals("sessions", NavigationAction.SESSIONS.getId());
        Assert.assertEquals("omaterm_navigation", NavigationSettings.PREFERENCES_NAME);
        Assert.assertEquals("shortcut_bar", Menu.SHORTCUT_BAR.getKey());
        Assert.assertEquals("more_menu", Menu.MORE.getKey());
    }

    /** Stored by v0.5.0, which allowed four shortcuts. */
    @Test
    public void testExistingBarIsKept() {
        String stored = "chatgpt:1,watts:1,shell:0,ssh:1,sessions:1";
        store(Menu.SHORTCUT_BAR, stored);
        Assert.assertEquals(Arrays.asList(NavigationAction.CHATGPT, NavigationAction.WATTS, NavigationAction.SSH,
            NavigationAction.SESSIONS), getBar());
        Assert.assertEquals(stored, getPreferences().getString(Menu.SHORTCUT_BAR.getKey(), null));

        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SHELL, true));
        Assert.assertEquals(Arrays.asList(NavigationAction.CHATGPT, NavigationAction.WATTS, NavigationAction.SHELL,
            NavigationAction.SSH, NavigationAction.SESSIONS), new NavigationSettings(mContext).getVisibleActions(Menu.SHORTCUT_BAR));
    }

    /** A bar without Assistant, as it was the default before, stays like that once it was customized. */
    @Test
    public void testCustomizedBarWithoutAssistantIsKept() {
        store(Menu.SHORTCUT_BAR, "shell:1,watts:1,ssh:1,sessions:1,chatgpt:0");
        Assert.assertEquals(Arrays.asList(NavigationAction.SHELL, NavigationAction.WATTS, NavigationAction.SSH,
            NavigationAction.SESSIONS), getBar());
    }

    @Test
    public void testDefaults() {
        assertDefaults("fresh");
        Assert.assertTrue(getPreferences().getAll().isEmpty());
    }

    @Test
    public void testEveryActionIsConfigurableOrLocked() {
        EnumSet<NavigationAction> actions = EnumSet.of(NavigationAction.SETTINGS);
        for (Item item : mSettings.getItems(Menu.MORE)) actions.add(item.action);
        Assert.assertEquals(EnumSet.allOf(NavigationAction.class), actions);
    }

    @Test
    public void testReorderAndPersist() {
        Assert.assertTrue(mSettings.move(Menu.SHORTCUT_BAR, NavigationAction.SSH, true));
        Assert.assertTrue(mSettings.move(Menu.MORE, NavigationAction.RENAME_SESSION, false));
        Assert.assertFalse(mSettings.isDefault());

        // Another instance, like after a restart.
        NavigationSettings settings = new NavigationSettings(mContext);
        Assert.assertEquals(Arrays.asList(NavigationAction.WATTS, NavigationAction.SSH, NavigationAction.SHELL,
            NavigationAction.CHATGPT, NavigationAction.SESSIONS), settings.getVisibleActions(Menu.SHORTCUT_BAR));
        Assert.assertEquals(Arrays.asList(NavigationAction.RECOVERY_SESSION, NavigationAction.RENAME_SESSION),
            settings.getVisibleActions(Menu.MORE).subList(0, 2));
    }

    @Test
    public void testMoveStopsAtTheEnds() {
        Assert.assertFalse(mSettings.move(Menu.SHORTCUT_BAR, NavigationAction.WATTS, true));
        Assert.assertFalse(mSettings.move(Menu.SHORTCUT_BAR, NavigationAction.SESSIONS, false));
        assertDefaults("not moved");
    }

    @Test
    public void testMenusAreIndependent() {
        Assert.assertTrue(mSettings.setVisible(Menu.MORE, NavigationAction.PASTE, false));
        Assert.assertEquals(DEFAULT_BAR, getBar());
        Assert.assertFalse(getPreferences().contains(Menu.SHORTCUT_BAR.getKey()));

        String more = getPreferences().getString(Menu.MORE.getKey(), null);
        Assert.assertNotNull(more);
        Assert.assertTrue(mSettings.move(Menu.SHORTCUT_BAR, NavigationAction.WATTS, false));
        Assert.assertEquals(more, getPreferences().getString(Menu.MORE.getKey(), null));
    }

    @Test
    public void testSettingsIsLocked() {
        Assert.assertFalse(mSettings.canToggle(Menu.MORE, NavigationAction.SETTINGS));
        Assert.assertFalse(mSettings.setVisible(Menu.MORE, NavigationAction.SETTINGS, false));
        Assert.assertFalse(mSettings.move(Menu.MORE, NavigationAction.SETTINGS, true));

        // Not even by a stored configuration.
        store(Menu.MORE, "settings:0,paste:1");
        List<NavigationAction> more = getMore();
        Assert.assertEquals(more.size() - 1, more.indexOf(NavigationAction.SETTINGS));

        // Also if everything else is hidden.
        for (Item item : mSettings.getItems(Menu.MORE)) mSettings.setVisible(Menu.MORE, item.action, false);
        Assert.assertEquals(Arrays.asList(NavigationAction.SETTINGS), getMore());
    }

    @Test
    public void testBarHasOneToFiveShortcuts() {
        Assert.assertEquals(DEFAULT_BAR, getBar());

        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SHELL, false));
        Assert.assertEquals(Arrays.asList(NavigationAction.WATTS, NavigationAction.SSH, NavigationAction.CHATGPT,
            NavigationAction.SESSIONS), getBar());

        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.WATTS, false));
        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SSH, false));
        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SESSIONS, false));
        Assert.assertFalse("Last one", mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, false));
    }

    @Test
    public void testHiddenShortcutsStayInMore() {
        for (NavigationAction shortcut : DEFAULT_BAR) {
            Assert.assertFalse(getMore().contains(shortcut));
            Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, shortcut, false));
            Assert.assertTrue(shortcut.getId(), getMore().contains(shortcut));
            Assert.assertFalse(mSettings.canToggle(Menu.MORE, shortcut));

            // It must not stay in the More menu after it is back in the bar.
            Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, shortcut, true));
            Assert.assertFalse(shortcut.getId(), getMore().contains(shortcut));
        }
        assertDefaults("all shown again");
    }

    @Test
    public void testLegacyProviderPickerEntryIsIgnored() {
        store(Menu.MORE, "chatgpt:1,chatgpt_conversations:1,paste:1,watts:1,shell:1,ssh:1,sessions:1");
        Assert.assertEquals(DEFAULT_MORE, getMore());
        Assert.assertFalse(getMore().contains(NavigationAction.CHATGPT));
        Assert.assertFalse(mSettings.canToggle(Menu.MORE, NavigationAction.CHATGPT));

        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, false));
        Assert.assertTrue(getMore().contains(NavigationAction.CHATGPT));

        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, true));
        Assert.assertFalse(getMore().contains(NavigationAction.CHATGPT));
        Assert.assertEquals("The choice is kept", "chatgpt:1,chatgpt_conversations:1,paste:1,watts:1,shell:1,ssh:1,sessions:1",
            getPreferences().getString(Menu.MORE.getKey(), null));
    }

    @Test
    public void testInvalidConfigurationsAreRecovered() {
        for (String value : new String[]{"", ",", ":", "garbage", "watts", "removed_action:1", "watts:2,paste:yes",
            ":1,:0", "\n"}) {
            store(Menu.SHORTCUT_BAR, value);
            store(Menu.MORE, value);
            assertDefaults(value);
        }

        store(Menu.SHORTCUT_BAR, "watts:0,shell:0,ssh:0,sessions:0,chatgpt:0");
        Assert.assertEquals("Nothing visible", DEFAULT_BAR, getBar());

        store(Menu.SHORTCUT_BAR, "chatgpt:1,sessions:1,ssh:1,shell:1,watts:1");
        Assert.assertEquals("All five", Arrays.asList(NavigationAction.CHATGPT, NavigationAction.SESSIONS,
            NavigationAction.SSH, NavigationAction.SHELL, NavigationAction.WATTS), getBar());
    }

    @Test
    public void testPreferenceWithWrongTypeIsIgnored() {
        getPreferences().edit().putInt(Menu.SHORTCUT_BAR.getKey(), 1).putBoolean(Menu.MORE.getKey(), true).commit();
        assertDefaults("wrong type");

        Assert.assertTrue(mSettings.move(Menu.SHORTCUT_BAR, NavigationAction.WATTS, false));
        Assert.assertEquals(NavigationAction.SHELL, getBar().get(0));
    }

    @Test
    public void testValidPartsOfInvalidConfigurationAreKept() {
        store(Menu.SHORTCUT_BAR, "ssh:1,removed_action:1,watts:1,ssh:0,paste:1,sessions:0,shell:1,chatgpt:0");
        Assert.assertEquals(Arrays.asList(NavigationAction.SSH, NavigationAction.WATTS, NavigationAction.SHELL), getBar());
    }

    /** A menu that was changed before Copy transcript and Clear were added. */
    @Test
    public void testNewActionsAreAddedToCustomizedMenu() {
        store(Menu.MORE, "chatgpt:1,paste:0,keyboard:1,help:1,rename_session:1,recovery_session:0,extra_keys:1," +
            "select_url:0,share_transcript:1,autofill_username:0,autofill_password:0,reset_terminal:0," +
            "kill_process:0,keep_screen_on:0,report_issue:0,watts:0,shell:0,ssh:0,sessions:0");

        // With Assistant hidden from the bar, so that it belongs into this menu.
        Assert.assertTrue(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, false));
        Assert.assertEquals(Arrays.asList(NavigationAction.CHATGPT,
            NavigationAction.ENTER, NavigationAction.TAB, NavigationAction.CLEAR, NavigationAction.KEYBOARD,
            NavigationAction.COPY_TRANSCRIPT,
            NavigationAction.HELP, NavigationAction.RENAME_SESSION,
            NavigationAction.EXTRA_KEYS, NavigationAction.SHARE_TRANSCRIPT, NavigationAction.SETTINGS), getMore());

        // They can then be hidden and moved like any other.
        Assert.assertTrue(mSettings.setVisible(Menu.MORE, NavigationAction.CLEAR, false));
        Assert.assertTrue(mSettings.move(Menu.MORE, NavigationAction.COPY_TRANSCRIPT, true));
        Assert.assertEquals(Arrays.asList(NavigationAction.CHATGPT,
            NavigationAction.ENTER, NavigationAction.TAB, NavigationAction.COPY_TRANSCRIPT), getMore().subList(0, 4));
    }

    @Test
    public void testEnterAndTabAreAddedToExistingPreferences() {
        String legacyMore = "clear:0,help:1,paste:1,keyboard:0,copy_transcript:1,rename_session:1," +
            "recovery_session:1,extra_keys:1,chatgpt:1,chatgpt_conversations:0,select_url:0,share_transcript:0," +
            "autofill_username:0,autofill_password:0,reset_terminal:0,kill_process:0,keep_screen_on:0," +
            "report_issue:0,watts:0,shell:0,ssh:0,sessions:0";
        String legacyBar = "sessions:1,watts:1,shell:0,ssh:1,chatgpt:1";
        store(Menu.MORE, legacyMore);
        store(Menu.SHORTCUT_BAR, legacyBar);

        Assert.assertEquals(Arrays.asList(NavigationAction.HELP, NavigationAction.PASTE, NavigationAction.ENTER,
            NavigationAction.TAB, NavigationAction.COPY_TRANSCRIPT, NavigationAction.RENAME_SESSION,
            NavigationAction.RECOVERY_SESSION,
            NavigationAction.EXTRA_KEYS, NavigationAction.SHELL, NavigationAction.SETTINGS), getMore());
        Assert.assertEquals(Arrays.asList(NavigationAction.SESSIONS, NavigationAction.WATTS,
            NavigationAction.SSH, NavigationAction.CHATGPT), getBar());
        Assert.assertEquals(legacyMore, getPreferences().getString(Menu.MORE.getKey(), null));
        Assert.assertEquals(legacyBar, getPreferences().getString(Menu.SHORTCUT_BAR.getKey(), null));

        Assert.assertTrue(mSettings.move(Menu.MORE, NavigationAction.ENTER, true));
        Assert.assertTrue(mSettings.setVisible(Menu.MORE, NavigationAction.ENTER, false));
        NavigationSettings reloaded = new NavigationSettings(mContext);
        Assert.assertFalse(reloaded.getVisibleActions(Menu.MORE).contains(NavigationAction.ENTER));
        Assert.assertTrue(reloaded.setVisible(Menu.MORE, NavigationAction.ENTER, true));
        Assert.assertEquals(Arrays.asList(NavigationAction.HELP, NavigationAction.ENTER, NavigationAction.PASTE),
            getMore().subList(0, 3));

        Assert.assertTrue(mSettings.move(Menu.MORE, NavigationAction.TAB, true));
        Assert.assertEquals(getMore().indexOf(NavigationAction.PASTE) - 1, getMore().indexOf(NavigationAction.TAB));
        Assert.assertTrue(mSettings.setVisible(Menu.MORE, NavigationAction.TAB, false));
        Assert.assertFalse(new NavigationSettings(mContext).getVisibleActions(Menu.MORE).contains(NavigationAction.TAB));
    }

    @Test
    public void testEnterCannotBeAddedToTheShortcutBar() {
        store(Menu.SHORTCUT_BAR, "enter:1,watts:1,shell:1,ssh:1,chatgpt:1,sessions:1");
        Assert.assertEquals(DEFAULT_BAR, getBar());
        Assert.assertEquals(DEFAULT_BAR.size(), mSettings.getItems(Menu.SHORTCUT_BAR).size());
        Assert.assertFalse(mSettings.canToggle(Menu.SHORTCUT_BAR, NavigationAction.ENTER));
        Assert.assertFalse(mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.ENTER, true));
        Assert.assertFalse(mSettings.move(Menu.SHORTCUT_BAR, NavigationAction.ENTER, true));
    }

    @Test
    public void testMissingActionsGetTheirDefaultPosition() {
        List<String> entries = new ArrayList<>();
        for (Item item : mSettings.getItems(Menu.MORE))
            if (item.action != NavigationAction.PASTE)
                entries.add(item.action.getId() + (item.isVisible ? ":1" : ":0"));
        // Swap the first two, so that it is not the default.
        entries.add(0, entries.remove(1));
        store(Menu.MORE, String.join(",", entries));

        List<NavigationAction> more = getMore();
        Assert.assertEquals(NavigationAction.RECOVERY_SESSION, more.get(0));
        Assert.assertEquals(more.indexOf(NavigationAction.COPY_TRANSCRIPT) + 1, more.indexOf(NavigationAction.PASTE));
    }

    @Test
    public void testRestoreDefaults() {
        mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SHELL, false);
        mSettings.move(Menu.MORE, NavigationAction.PASTE, true);
        mSettings.setVisible(Menu.MORE, NavigationAction.HELP, true);
        Assert.assertFalse(mSettings.isDefault());

        mSettings.restoreDefaults();
        assertDefaults("restored");
        Assert.assertTrue(getPreferences().getAll().isEmpty());
    }

    @Test
    public void testLauncherSettingsAreNotChanged() {
        LauncherSettings launcher = new LauncherSettings(mContext);
        SshDestination host = SshDestination.parse("me@laptop");
        Assert.assertNotNull(host);
        launcher.addSavedHost(host);
        launcher.setDefaultSshHost(host);
        launcher.setLaunchMode(LauncherSettings.LaunchMode.CLOUD);

        mSettings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SSH, false);
        mSettings.restoreDefaults();

        Assert.assertEquals(host.toString(), String.valueOf(launcher.getDefaultSshHost()));
        Assert.assertEquals(LauncherSettings.LaunchMode.CLOUD, launcher.getLaunchMode());
    }

}
