package com.termux.app.fragments.settings;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import com.termux.R;
import com.termux.app.terminal.TerminalPalette;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;

/**
 * Shows a card for each {@link OmaTermTheme}, which opens a preview. The activity is recreated when the theme
 * changes, so the cards do not need to be updated.
 */
@Keep
public class ThemesPreferencesFragment extends PreferenceFragmentCompat {

    static final String KEY_RESET = "theme_reset";
    static final String KEY_USER_COLORS = "theme_user_colors";

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getPreferenceManager().getContext();
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        OmaTermTheme currentTheme = ThemeManager.getSelectedTheme(context);

        for (OmaTermTheme theme : OmaTermTheme.values()) {
            Preference card = new ThemePreference(context, theme, theme == currentTheme);
            card.setOnPreferenceClickListener(preference -> {
                showPreview(theme);
                return true;
            });
            screen.addPreference(card);
        }

        Preference reset = new Preference(context);
        reset.setKey(KEY_RESET);
        reset.setPersistent(false);
        reset.setIcon(R.drawable.ic_pref_reset);
        reset.setTitle(R.string.theme_reset_title);
        reset.setSummary(R.string.theme_reset_summary);
        reset.setEnabled(currentTheme != OmaTermTheme.DEFAULT);
        reset.setOnPreferenceClickListener(preference -> {
            ThemeManager.selectTheme(requireContext(), OmaTermTheme.DEFAULT);
            return true;
        });
        screen.addPreference(reset);

        Preference userColors = new Preference(context);
        userColors.setKey(KEY_USER_COLORS);
        userColors.setPersistent(false);
        userColors.setSelectable(false);
        userColors.setIconSpaceReserved(true);
        userColors.setTitle(R.string.theme_user_colors_title);
        userColors.setSummary(R.string.theme_user_colors_summary);
        userColors.setVisible(TerminalPalette.hasUserColors());
        screen.addPreference(userColors);

        setPreferenceScreen(screen);
    }

    private void showPreview(@NonNull OmaTermTheme theme) {
        FragmentManager fragmentManager = getParentFragmentManager();
        // Ignore a second tap before the dialog is shown.
        if (fragmentManager.isStateSaved() || fragmentManager.findFragmentByTag(ThemePreviewDialogFragment.TAG) != null)
            return;
        ThemePreviewDialogFragment.newInstance(theme).showNow(fragmentManager, ThemePreviewDialogFragment.TAG);
    }

}
