package com.termux.app.fragments.settings;

import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Toast;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceDataStore;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.terminal.LauncherSettings;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.app.terminal.SshDestination;

@Keep
public class WattsPreferencesFragment extends PreferenceFragmentCompat {

    static final String KEY_LAUNCH_MODE = "watts_launch_mode";
    static final String KEY_LOCAL_EXECUTABLE = "watts_local_executable";
    static final String KEY_REMOTE_HOST = "watts_remote_host";
    static final String KEY_REMOTE_EXECUTABLE = "watts_remote_executable";
    static final String KEY_RESET_LAUNCH_MODE = "watts_reset_launch_mode";

    private interface TextSetter {
        /** Returns {@code false} if {@code value} is not valid. */
        boolean set(@NonNull String value);
    }

    private LauncherSettings mSettings;
    @Nullable private String mLocalExecutableProperty;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getContext();
        if (context == null) return;

        mSettings = new LauncherSettings(context);
        getPreferenceManager().setPreferenceDataStore(new WattsPreferencesDataStore(mSettings));
        setPreferencesFromResource(R.xml.watts_preferences, rootKey);

        EditTextPreference localExecutable = findPreference(KEY_LOCAL_EXECUTABLE);
        if (localExecutable != null) {
            localExecutable.setSummaryProvider(preference -> getLocalExecutableSummary());
            configureText(localExecutable, R.string.error_watts_invalid_local_executable, value -> {
                if (!mSettings.setLocalExecutable(value)) return false;
                localExecutable.setText(mSettings.getLocalExecutable());
                return true;
            });
        }

        EditTextPreference remoteExecutable = findPreference(KEY_REMOTE_EXECUTABLE);
        if (remoteExecutable != null) {
            remoteExecutable.setSummaryProvider(preference -> mSettings.getRemoteExecutable());
            configureText(remoteExecutable, R.string.error_watts_invalid_remote_executable, value -> {
                if (!mSettings.setRemoteExecutable(value)) return false;
                remoteExecutable.setText(mSettings.getRemoteExecutable());
                return true;
            });
        }

        ListPreference remoteHost = findPreference(KEY_REMOTE_HOST);
        if (remoteHost != null) {
            remoteHost.setSummaryProvider(preference -> {
                SshDestination host = mSettings.getRemoteHost();
                return host == null ? getString(R.string.watts_remote_host_not_set) : host.toString();
            });
        }

        Preference reset = findPreference(KEY_RESET_LAUNCH_MODE);
        if (reset != null) {
            reset.setOnPreferenceClickListener(preference -> {
                mSettings.setLaunchMode(LaunchMode.ASK);
                refresh();
                Toast.makeText(requireContext(), R.string.msg_watts_launch_mode_reset, Toast.LENGTH_SHORT).show();
                return true;
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // The hosts can be changed by the ssh settings, and the files by the user.
        refresh();
    }

    private void refresh() {
        if (mSettings == null) return;

        mLocalExecutableProperty = LauncherSettings.readLocalExecutableProperty();
        EditTextPreference localExecutable = findPreference(KEY_LOCAL_EXECUTABLE);
        if (localExecutable != null) localExecutable.setText(mSettings.getLocalExecutable());

        ListPreference launchMode = findPreference(KEY_LAUNCH_MODE);
        if (launchMode != null) launchMode.setValue(mSettings.getLaunchMode().getValue());

        ListPreference remoteHost = findPreference(KEY_REMOTE_HOST);
        if (remoteHost != null)
            SshPreferencesFragment.setHosts(remoteHost, mSettings.getHosts(), mSettings.getRemoteHost());
    }

    @NonNull
    private String getLocalExecutableSummary() {
        String path = mSettings.resolveLocalExecutable(mLocalExecutableProperty).getPath();
        if (mSettings.getLocalExecutable() != null)
            return path;
        else if (mLocalExecutableProperty != null && !mLocalExecutableProperty.trim().isEmpty())
            return getString(R.string.watts_local_executable_from_property, path, LauncherSettings.KEY_WATTS_CLI_PATH);
        else
            return getString(R.string.watts_local_executable_default, path);
    }

    private void configureText(@NonNull EditTextPreference preference, @StringRes int error, @NonNull TextSetter setter) {
        preference.setOnBindEditTextListener(editText -> {
            editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            editText.setSelection(editText.getText().length());
        });
        preference.setOnPreferenceChangeListener((p, value) -> {
            if (!setter.set(String.valueOf(value)))
                Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show();
            // The setter has already updated the preference with the normalized value.
            return false;
        });
    }

}

/** Stores the list preferences. The text ones are validated and stored by the fragment. */
class WattsPreferencesDataStore extends PreferenceDataStore {

    private final LauncherSettings mSettings;

    WattsPreferencesDataStore(@NonNull LauncherSettings settings) {
        mSettings = settings;
    }

    @Override
    public void putString(String key, @Nullable String value) {
        if (key == null) return;

        switch (key) {
            case WattsPreferencesFragment.KEY_LAUNCH_MODE:
                mSettings.setLaunchMode(LaunchMode.of(value));
                break;
            case WattsPreferencesFragment.KEY_REMOTE_HOST:
                mSettings.setRemoteHost(SshDestination.parse(value));
                break;
            default:
                break;
        }
    }

    @Nullable
    @Override
    public String getString(String key, @Nullable String defValue) {
        String value = null;
        switch (key) {
            case WattsPreferencesFragment.KEY_LAUNCH_MODE:
                value = mSettings.getLaunchMode().getValue();
                break;
            case WattsPreferencesFragment.KEY_LOCAL_EXECUTABLE:
                value = mSettings.getLocalExecutable();
                break;
            case WattsPreferencesFragment.KEY_REMOTE_HOST:
                SshDestination host = mSettings.getRemoteHost();
                value = host == null ? null : host.toString();
                break;
            case WattsPreferencesFragment.KEY_REMOTE_EXECUTABLE:
                value = mSettings.getRemoteExecutable();
                break;
            default:
                break;
        }
        return value == null ? defValue : value;
    }

}
