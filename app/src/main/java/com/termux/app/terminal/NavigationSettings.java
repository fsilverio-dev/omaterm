package com.termux.app.terminal;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.shared.logger.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Stores the order and visibility of the actions in the shortcut bar and the More menu, independently of each
 * other. This is the only place that stores or resolves them.
 *
 * Each menu is stored as {@code id:1,id:0,...}, with 1 for visible actions. Entries that are invalid, repeated or
 * not known are ignored. Actions that are missing, like those added by a later version, are inserted after the one
 * that precedes them by default. A menu with the default configuration is not stored.
 */
public final class NavigationSettings {

    /** A menu with its actions in the default order: first those visible by default, then the others. */
    public enum Menu {
        /** The More button is always shown after these, so it is not one of them. */
        SHORTCUT_BAR("shortcut_bar", 1, 5,
            Arrays.asList(NavigationAction.WATTS, NavigationAction.SHELL, NavigationAction.SSH,
                NavigationAction.CHATGPT, NavigationAction.SESSIONS),
            Collections.emptyList()),

        /** {@link NavigationAction#SETTINGS} is always shown after these, so it is not one of them. */
        MORE("more_menu", 0, Integer.MAX_VALUE,
            Arrays.asList(NavigationAction.RENAME_SESSION, NavigationAction.RECOVERY_SESSION,
                NavigationAction.EXTRA_KEYS, NavigationAction.KEYBOARD, NavigationAction.COPY_TRANSCRIPT,
                NavigationAction.PASTE, NavigationAction.CLEAR, NavigationAction.CHATGPT,
                NavigationAction.CHATGPT_CONVERSATIONS),
            Arrays.asList(NavigationAction.SELECT_URL, NavigationAction.SHARE_TRANSCRIPT,
                NavigationAction.AUTOFILL_USERNAME, NavigationAction.AUTOFILL_PASSWORD,
                NavigationAction.RESET_TERMINAL, NavigationAction.KILL_PROCESS, NavigationAction.KEEP_SCREEN_ON,
                NavigationAction.HELP, NavigationAction.REPORT_ISSUE, NavigationAction.WATTS,
                NavigationAction.SHELL, NavigationAction.SSH, NavigationAction.SESSIONS));

        private final String mKey;
        private final int mMinVisible;
        private final int mMaxVisible;
        private final List<Item> mDefaults;

        Menu(String key, int minVisible, int maxVisible, List<NavigationAction> visible, List<NavigationAction> hidden) {
            mKey = key;
            mMinVisible = minVisible;
            mMaxVisible = maxVisible;

            List<Item> defaults = new ArrayList<>();
            for (NavigationAction action : visible) defaults.add(new Item(action, true));
            for (NavigationAction action : hidden) defaults.add(new Item(action, false));
            mDefaults = Collections.unmodifiableList(defaults);
        }

        @NonNull
        @VisibleForTesting
        public String getKey() {
            return mKey;
        }
    }

    public static final class Item {
        @NonNull public final NavigationAction action;
        public final boolean isVisible;

        Item(@NonNull NavigationAction action, boolean isVisible) {
            this.action = action;
            this.isVisible = isVisible;
        }
    }

    @VisibleForTesting
    public static final String PREFERENCES_NAME = "omaterm_navigation";

    private static final String LOG_TAG = "NavigationSettings";

    private final SharedPreferences mPreferences;

    public NavigationSettings(@NonNull Context context) {
        mPreferences = context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }



    /** Get all configurable actions of {@code menu} in their order, including the hidden ones. */
    @NonNull
    public List<Item> getItems(@NonNull Menu menu) {
        List<Item> items = load(menu);
        if (menu != Menu.MORE) return items;

        for (int i = 0; i < items.size(); i++) {
            NavigationAction action = items.get(i).action;
            if (isRequiredInMore(action)) items.set(i, new Item(action, true));
            else if (isRedundantInMore(action)) items.set(i, new Item(action, false));
        }
        return items;
    }

    /** Get the actions to show in {@code menu}, including the locked one at the end of the More menu. */
    @NonNull
    public List<NavigationAction> getVisibleActions(@NonNull Menu menu) {
        List<NavigationAction> actions = new ArrayList<>();
        for (Item item : getItems(menu))
            if (item.isVisible) actions.add(item.action);
        if (menu == Menu.MORE) actions.add(NavigationAction.SETTINGS);
        return actions;
    }

    /** Whether the More menu always shows {@code action}, since it is a shortcut that is hidden from the bar. */
    public boolean isRequiredInMore(@NonNull NavigationAction action) {
        // Without the Assistant shortcut, its long press is missing too.
        if (action == NavigationAction.CHATGPT_CONVERSATIONS) action = NavigationAction.CHATGPT;
        List<Item> shortcuts = load(Menu.SHORTCUT_BAR);
        int index = indexOf(shortcuts, action);
        return index >= 0 && !shortcuts.get(index).isVisible;
    }

    /**
     * Whether the More menu never shows {@code action}, since the Assistant shortcut in the bar provides it. What the
     * user has chosen for the More menu stays stored.
     */
    public boolean isRedundantInMore(@NonNull NavigationAction action) {
        if (action != NavigationAction.CHATGPT && action != NavigationAction.CHATGPT_CONVERSATIONS) return false;
        List<Item> shortcuts = load(Menu.SHORTCUT_BAR);
        return shortcuts.get(indexOf(shortcuts, NavigationAction.CHATGPT)).isVisible;
    }

    /** Whether {@code action} can be shown if it is hidden, or hidden if it is shown. */
    public boolean canToggle(@NonNull Menu menu, @NonNull NavigationAction action) {
        List<Item> items = load(menu);
        int index = indexOf(items, action);
        if (index < 0 || (menu == Menu.MORE && (isRequiredInMore(action) || isRedundantInMore(action)))) return false;

        int visibleCount = countVisible(items);
        return items.get(index).isVisible ? visibleCount > menu.mMinVisible : visibleCount < menu.mMaxVisible;
    }

    /** @return Returns {@code false} if this is not possible, in which case nothing is changed. */
    public boolean setVisible(@NonNull Menu menu, @NonNull NavigationAction action, boolean isVisible) {
        if (!canToggle(menu, action)) return false;

        List<Item> items = load(menu);
        int index = indexOf(items, action);
        if (items.get(index).isVisible == isVisible) return true;
        items.set(index, new Item(action, isVisible));
        save(menu, items);
        return true;
    }

    /**
     * Swap {@code action} with the previous or next one.
     *
     * @return Returns {@code false} if there is none, in which case nothing is changed.
     */
    public boolean move(@NonNull Menu menu, @NonNull NavigationAction action, boolean up) {
        List<Item> items = load(menu);
        int index = indexOf(items, action);
        int newIndex = up ? index - 1 : index + 1;
        if (index < 0 || newIndex < 0 || newIndex >= items.size()) return false;

        Collections.swap(items, index, newIndex);
        save(menu, items);
        return true;
    }

    public boolean isDefault() {
        for (Menu menu : Menu.values())
            if (!serialize(load(menu)).equals(serialize(menu.mDefaults))) return false;
        return true;
    }

    public void restoreDefaults() {
        SharedPreferences.Editor editor = mPreferences.edit();
        for (Menu menu : Menu.values()) editor.remove(menu.mKey);
        editor.apply();
    }



    /** Get the configuration as chosen by the user, without the shortcuts that the More menu has to show. */
    @NonNull
    private List<Item> load(@NonNull Menu menu) {
        List<Item> items = new ArrayList<>();
        int visibleCount = 0;

        for (String entry : getStoredEntries(menu)) {
            int separator = entry.indexOf(':');
            if (separator < 0) continue;
            NavigationAction action = NavigationAction.of(entry.substring(0, separator));
            String state = entry.substring(separator + 1);
            if (action == null || indexOf(menu.mDefaults, action) < 0 || indexOf(items, action) >= 0 ||
                !(state.equals("0") || state.equals("1"))) continue;

            boolean isVisible = state.equals("1") && visibleCount < menu.mMaxVisible;
            if (isVisible) visibleCount++;
            items.add(new Item(action, isVisible));
        }

        int nextIndex = 0;
        for (Item item : menu.mDefaults) {
            int index = indexOf(items, item.action);
            if (index < 0) {
                index = nextIndex;
                boolean isVisible = item.isVisible && visibleCount < menu.mMaxVisible;
                if (isVisible) visibleCount++;
                items.add(index, new Item(item.action, isVisible));
            }
            nextIndex = index + 1;
        }

        return visibleCount < menu.mMinVisible ? new ArrayList<>(menu.mDefaults) : items;
    }

    @NonNull
    private String[] getStoredEntries(@NonNull Menu menu) {
        String value = null;
        try {
            value = mPreferences.getString(menu.mKey, null);
        } catch (ClassCastException e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Ignoring invalid preference " + menu.mKey, e);
        }
        return value == null ? new String[0] : value.split(",");
    }

    private void save(@NonNull Menu menu, @NonNull List<Item> items) {
        String value = serialize(items);
        // A null value removes the key, so that the menu follows the defaults of later versions.
        mPreferences.edit().putString(menu.mKey, getStoredValue(menu, value)).apply();
    }

    @Nullable
    private static String getStoredValue(@NonNull Menu menu, @NonNull String value) {
        return value.equals(serialize(menu.mDefaults)) ? null : value;
    }

    @NonNull
    private static String serialize(@NonNull List<Item> items) {
        StringBuilder value = new StringBuilder();
        for (Item item : items) {
            if (value.length() > 0) value.append(',');
            value.append(item.action.getId()).append(item.isVisible ? ":1" : ":0");
        }
        return value.toString();
    }

    private static int indexOf(@NonNull List<Item> items, @NonNull NavigationAction action) {
        for (int i = 0; i < items.size(); i++)
            if (items.get(i).action == action) return i;
        return -1;
    }

    private static int countVisible(@NonNull List<Item> items) {
        int count = 0;
        for (Item item : items)
            if (item.isVisible) count++;
        return count;
    }

}
