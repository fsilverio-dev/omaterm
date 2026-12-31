package com.termux.app.fragments.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.terminal.LauncherSettings;
import com.termux.app.terminal.SshDestination;
import com.termux.app.terminal.SshHostPicker;

import java.util.LinkedHashSet;
import java.util.List;

/** Manages the saved ssh hosts of the app, and shows those of the user's ssh config, which is never changed. */
@Keep
public class SshPreferencesFragment extends PreferenceFragmentCompat {

    static final String KEY_DEFAULT_HOST = "ssh_default_host";

    private LauncherSettings mSettings;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getContext();
        if (context == null) return;

        mSettings = new LauncherSettings(context);
        setPreferencesFromResource(R.xml.ssh_preferences, rootKey);

        ListPreference defaultHost = findPreference(KEY_DEFAULT_HOST);
        if (defaultHost != null) {
            defaultHost.setSummaryProvider(preference -> {
                SshDestination host = mSettings.getDefaultSshHost();
                return host == null ? getString(R.string.ssh_default_host_not_set) : host.toString();
            });
            defaultHost.setOnPreferenceChangeListener((preference, value) -> {
                mSettings.setDefaultSshHost(SshDestination.parse(String.valueOf(value)));
                return true;
            });
        }

        Preference add = findPreference("ssh_add_host");
        if (add != null) {
            add.setOnPreferenceClickListener(preference -> {
                SshHostPicker.enter(requireActivity(), R.string.action_ssh_save, null, host -> {
                    mSettings.addSavedHost(host);
                    refresh();
                });
                return true;
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        // Dialogs can outlive the view of the fragment.
        Context context = getContext();
        if (context == null || mSettings == null) return;

        ListPreference defaultHost = findPreference(KEY_DEFAULT_HOST);
        if (defaultHost != null) setHosts(defaultHost, mSettings.getHosts(), mSettings.getDefaultSshHost());

        PreferenceCategory savedHosts = findPreference("ssh_saved_hosts");
        if (savedHosts != null) {
            savedHosts.removeAll();
            List<String> hosts = mSettings.getSavedHosts();
            for (String host : hosts) {
                Preference preference = addPreference(context, savedHosts, host);
                preference.setIcon(R.drawable.ic_shortcut_ssh);
                preference.setOnPreferenceClickListener(p -> {
                    showHostActions(host);
                    return true;
                });
            }
            if (hosts.isEmpty())
                addPreference(context, savedHosts, getString(R.string.ssh_no_saved_hosts)).setSelectable(false);
        }

        PreferenceCategory configHosts = findPreference("ssh_config_hosts");
        if (configHosts != null) {
            configHosts.removeAll();
            List<String> hosts = mSettings.getConfigHosts();
            for (String host : hosts) {
                Preference preference = addPreference(context, configHosts, host);
                preference.setIcon(R.drawable.ic_shortcut_ssh);
                preference.setSelectable(false);
            }
            if (hosts.isEmpty())
                addPreference(context, configHosts, getString(R.string.ssh_no_config_hosts)).setSelectable(false);
        }
    }

    /** Fill a preference with {@code hosts} and an empty value for none, and select {@code currentHost}. */
    static void setHosts(@NonNull ListPreference preference, @NonNull List<String> hosts, @Nullable SshDestination currentHost) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        values.add("");
        values.addAll(hosts);
        if (currentHost != null) values.add(currentHost.toString());

        String[] entryValues = values.toArray(new String[0]);
        String[] entries = entryValues.clone();
        entries[0] = preference.getContext().getString(R.string.ssh_host_ask);
        preference.setEntries(entries);
        preference.setEntryValues(entryValues);
        preference.setValue(currentHost == null ? "" : currentHost.toString());
    }

    @NonNull
    private Preference addPreference(@NonNull Context context, @NonNull PreferenceCategory category, @NonNull String title) {
        Preference preference = new Preference(context);
        preference.setPersistent(false);
        preference.setTitle(title);
        // Aligns the rows without an icon on every screen width.
        preference.setIconSpaceReserved(true);
        category.addPreference(preference);
        return preference;
    }

    private void showHostActions(@NonNull String host) {
        String[] actions = {getString(R.string.action_ssh_edit), getString(R.string.action_ssh_remove)};
        new AlertDialog.Builder(requireActivity())
            .setTitle(host)
            .setItems(actions, (dialog, which) -> {
                if (which == 0) {
                    SshHostPicker.enter(requireActivity(), R.string.action_ssh_save, host, newHost -> {
                        mSettings.replaceSavedHost(host, newHost);
                        refresh();
                    });
                } else {
                    mSettings.removeSavedHost(host);
                    refresh();
                }
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

}
