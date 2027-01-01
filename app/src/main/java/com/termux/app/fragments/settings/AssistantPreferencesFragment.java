package com.termux.app.fragments.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.CheckBoxPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.termux.R;
import com.termux.app.chatgpt.AssistantProvider;
import com.termux.app.chatgpt.AssistantSettings;
import com.termux.app.chatgpt.EmbeddedAssistant;

public final class AssistantPreferencesFragment extends PreferenceFragmentCompat {
    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = requireContext();
        getPreferenceManager().setSharedPreferencesName(AssistantSettings.STORE);
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        setPreferenceScreen(screen);

        AssistantProvider[] providers = AssistantProvider.values();
        String[] titles = new String[providers.length + 1];
        String[] ids = new String[titles.length];
        titles[0] = getString(R.string.assistant_choose_on_open);
        ids[0] = "";
        for (int i = 0; i < providers.length; i++) {
            titles[i + 1] = providers[i].title;
            ids[i + 1] = providers[i].name();
        }
        ListPreference defaultProvider = new ListPreference(context);
        defaultProvider.setKey(AssistantSettings.DEFAULT);
        defaultProvider.setTitle(R.string.assistant_default);
        defaultProvider.setIcon(R.drawable.ic_shortcut_chatgpt);
        defaultProvider.setEntries(titles);
        defaultProvider.setEntryValues(ids);
        defaultProvider.setDefaultValue("");
        defaultProvider.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        screen.addPreference(defaultProvider);

        SharedPreferences settings = getPreferenceManager().getSharedPreferences();
        ListPreference mode = new ListPreference(context);
        mode.setTitle(R.string.assistant_browser_mode);
        mode.setIcon(R.drawable.ic_pref_view);
        mode.setKey("assistant_browser_mode");
        mode.setPersistent(false);
        mode.setEntries(new CharSequence[]{getString(R.string.assistant_mode_custom_tab),
            getString(R.string.assistant_mode_embedded)});
        mode.setEntryValues(new CharSequence[]{"custom_tab", "embedded"});
        mode.setValue(settings.getBoolean(AssistantSettings.EMBEDDED, false) ? "embedded" : "custom_tab");
        mode.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        screen.addPreference(mode);

        SwitchPreferenceCompat remember = addSwitch(screen, AssistantSettings.REMEMBER, R.string.assistant_remember, true);
        remember.setOnPreferenceChangeListener((preference, value) -> {
            if (Boolean.FALSE.equals(value)) AssistantSettings.forgetSelection(context);
            return true;
        });
        CheckBoxPreference continueSession = new CheckBoxPreference(context);
        continueSession.setKey(AssistantSettings.CONTINUE_SESSION);
        continueSession.setTitle(R.string.assistant_continue_session);
        continueSession.setSummary(R.string.assistant_continue_session_summary);
        continueSession.setIconSpaceReserved(true);
        continueSession.setDefaultValue(true);
        screen.addPreference(continueSession);

        SwitchPreferenceCompat partial = addSwitch(screen, AssistantSettings.PARTIAL_TAB,
            R.string.assistant_partial_tab_title, false);
        partial.setSummary(R.string.assistant_partial_tab_summary);
        SwitchPreferenceCompat popups = addSwitch(screen, AssistantSettings.AUTOMATIC_POPUPS,
            R.string.assistant_auto_popup, false);
        popups.setSummary(R.string.assistant_auto_popup_summary);
        boolean embedded = "embedded".equals(mode.getValue());
        partial.setEnabled(!embedded);
        popups.setEnabled(embedded);
        mode.setOnPreferenceChangeListener((preference, value) -> {
            boolean useEmbedded = "embedded".equals(value);
            settings.edit().putBoolean(AssistantSettings.EMBEDDED, useEmbedded).apply();
            partial.setEnabled(!useEmbedded);
            popups.setEnabled(useEmbedded);
            return true;
        });

        Preference reset = new Preference(context);
        reset.setKey("reset_website_data");
        reset.setTitle(R.string.assistant_reset);
        reset.setIconSpaceReserved(true);
        reset.setSummary(R.string.assistant_reset_summary);
        reset.setOnPreferenceClickListener(preference -> {
            new AlertDialog.Builder(context)
                .setTitle(R.string.assistant_reset)
                .setMessage(R.string.assistant_reset_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    Context app = context.getApplicationContext();
                    EmbeddedAssistant.resetWebsiteData(app, () ->
                        Toast.makeText(app, R.string.assistant_reset_done, Toast.LENGTH_SHORT).show());
                })
                .show();
            return true;
        });
        screen.addPreference(reset);
    }

    private SwitchPreferenceCompat addSwitch(PreferenceScreen screen, String key, int title, boolean initialValue) {
        SwitchPreferenceCompat preference = new SwitchPreferenceCompat(screen.getContext());
        preference.setKey(key);
        preference.setTitle(title);
        preference.setIconSpaceReserved(true);
        preference.setDefaultValue(initialValue);
        screen.addPreference(preference);
        return preference;
    }
}
