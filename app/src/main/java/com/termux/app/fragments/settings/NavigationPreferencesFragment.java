package com.termux.app.fragments.settings;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.DrawableRes;
import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import com.termux.R;
import com.termux.app.terminal.NavigationAction;
import com.termux.app.terminal.NavigationSettings;
import com.termux.app.terminal.NavigationSettings.Item;
import com.termux.app.terminal.NavigationSettings.Menu;

import java.util.List;

/** Configures the shortcut bar and the More menu. The terminal uses the changes when it is shown again. */
@Keep
public class NavigationPreferencesFragment extends PreferenceFragmentCompat {

    static final String KEY_RESET = "navigation_reset";
    static final String KEY_LOCKED_MORE = "navigation_locked_more";
    static final String KEY_LOCKED_SETTINGS = "navigation_locked_settings";

    private NavigationSettings mSettings;
    private PreferenceCategory mShortcutBar;
    private PreferenceCategory mMoreMenu;
    private Preference mReset;

    @NonNull
    static String getKey(@NonNull Menu menu, @NonNull NavigationAction action) {
        return "navigation_" + menu.getKey() + "_" + action.getId();
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getPreferenceManager().getContext();
        mSettings = new NavigationSettings(context);

        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        mShortcutBar = addCategory(screen, R.string.navigation_shortcut_bar_header);
        mMoreMenu = addCategory(screen, R.string.navigation_more_menu_header);

        mReset = new Preference(context);
        mReset.setKey(KEY_RESET);
        mReset.setPersistent(false);
        mReset.setIcon(R.drawable.ic_pref_reset);
        mReset.setTitle(R.string.navigation_reset_title);
        mReset.setSummary(R.string.navigation_reset_summary);
        mReset.setOnPreferenceClickListener(preference -> {
            mSettings.restoreDefaults();
            refresh();
            return true;
        });
        screen.addPreference(mReset);

        refresh();
        setPreferenceScreen(screen);
    }

    @NonNull
    private static PreferenceCategory addCategory(@NonNull PreferenceScreen screen, @StringRes int title) {
        PreferenceCategory category = new PreferenceCategory(screen.getContext());
        category.setPersistent(false);
        category.setIconSpaceReserved(true);
        category.setTitle(title);
        // Must be added before its preferences, since a group needs the preference manager.
        screen.addPreference(category);
        return category;
    }

    /** Both menus are updated, since hiding a shortcut from the bar can make the More menu show it. */
    private void refresh() {
        fill(mShortcutBar, Menu.SHORTCUT_BAR);
        addLocked(mShortcutBar, KEY_LOCKED_MORE, R.drawable.ic_shortcut_more, R.string.shortcut_more,
            R.string.navigation_locked_more_summary);

        fill(mMoreMenu, Menu.MORE);
        addLocked(mMoreMenu, KEY_LOCKED_SETTINGS, NavigationAction.SETTINGS.getIcon(),
            NavigationAction.SETTINGS.getTitle(), R.string.navigation_locked_settings_summary);

        mReset.setEnabled(!mSettings.isDefault());
    }

    private void fill(@NonNull PreferenceCategory category, @NonNull Menu menu) {
        // The preferences that are added again keep their ids, since they have the same keys.
        category.removeAll();

        List<Item> items = mSettings.getItems(menu);
        int visibleCount = 0;
        for (Item item : items) if (item.isVisible) visibleCount++;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            NavigationPreference preference = new NavigationPreference(category.getContext(), item.action,
                i > 0, i < items.size() - 1, up -> {
                    mSettings.move(menu, item.action, up);
                    refresh();
                });
            preference.setKey(getKey(menu, item.action));
            preference.setChecked(item.isVisible);
            boolean canToggle = NavigationSettings.canToggle(menu, item, visibleCount);
            preference.setSelectable(canToggle);
            preference.setSummary(getSummary(menu, item, canToggle));
            preference.setOnPreferenceChangeListener((p, isVisible) -> {
                mSettings.setVisible(menu, item.action, (Boolean) isVisible);
                refresh();
                // Already replaced by one with the new state.
                return false;
            });
            category.addPreference(preference);
        }
    }

    @Nullable
    private String getSummary(@NonNull Menu menu, @NonNull Item item, boolean canToggle) {
        if (!canToggle) {
            if (menu == Menu.MORE) return getString(item.isVisible ?
                R.string.navigation_required_summary : R.string.navigation_in_bar_summary);
            return getString(item.isVisible ? R.string.navigation_last_shortcut_summary :
                R.string.navigation_bar_full_summary);
        }
        if (item.action == NavigationAction.AUTOFILL_USERNAME || item.action == NavigationAction.AUTOFILL_PASSWORD)
            return getString(R.string.navigation_autofill_summary);
        return null;
    }

    private static void addLocked(@NonNull PreferenceCategory category, @NonNull String key, @DrawableRes int icon,
                                  @StringRes int title, @StringRes int summary) {
        Preference preference = new Preference(category.getContext());
        preference.setKey(key);
        preference.setPersistent(false);
        preference.setSelectable(false);
        preference.setIcon(icon);
        preference.setTitle(title);
        preference.setSummary(summary);
        category.addPreference(preference);
    }

}
