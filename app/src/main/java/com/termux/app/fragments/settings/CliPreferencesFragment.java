package com.termux.app.fragments.settings;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Keep;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.CliProfile;
import com.termux.app.terminal.LauncherSettings;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.app.terminal.SshDestination;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** The launch configurations and remembered selection behind the CLI shortcut. */
@Keep
public final class CliPreferencesFragment extends PreferenceFragmentCompat {
    private LauncherSettings mSettings;

    @Override
    public void onCreatePreferences(Bundle state, String rootKey) {
        mSettings = new LauncherSettings(requireContext());
        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(requireContext()));
        refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        getPreferenceScreen().removeAll();
        for (CliProfile profile : mSettings.getProfiles()) {
            Preference row = addRow(title(profile), profile.mode == LaunchMode.LOCAL ?
                R.drawable.ic_watts_local : R.drawable.ic_watts_cloud);
            row.setKey(profile.id + ":" + profile.mode.getValue());
            String summary = profile.mode == LaunchMode.LOCAL ? getString(R.string.cli_mode_local) :
                profile.host == null ? getString(R.string.msg_watts_cloud_no_host) : profile.host.toString();
            row.setSummary(summary + " · " + profile.executable);
            row.setOnPreferenceClickListener(p -> {
                edit(profile, false);
                return true;
            });
        }
        Preference add = addRow(getString(R.string.cli_add_profile), R.drawable.ic_pref_add);
        add.setKey("cli_add_profile");
        add.setOnPreferenceClickListener(p -> {
            edit(new CliProfile(UUID.randomUUID().toString(), "", LaunchMode.CLOUD, "",
                Collections.emptyList(), "", null), true);
            return true;
        });
        addRow(getString(R.string.cli_watts_settings), R.drawable.ic_shortcut_watts).setIntent(
            SettingsActivity.newInstance(requireContext(), SettingsActivity.PAGE_WATTS));
        addRow(getString(R.string.watts_manage_hosts_title), R.drawable.ic_shortcut_ssh).setIntent(
            SettingsActivity.newInstance(requireContext(), SettingsActivity.PAGE_SSH));
        Preference reset = addRow(getString(R.string.watts_reset_launch_mode_title), R.drawable.ic_pref_reset);
        reset.setKey("cli_reset_selection");
        reset.setSummary(R.string.watts_reset_launch_mode_summary);
        reset.setOnPreferenceClickListener(p -> {
            mSettings.resetLaunchMode();
            Toast.makeText(requireContext(), R.string.msg_watts_launch_mode_reset,
                Toast.LENGTH_SHORT).show();
            return true;
        });
    }

    private Preference addRow(String title, int icon) {
        Preference row = new Preference(requireContext());
        row.setTitle(title);
        row.setIcon(icon);
        getPreferenceScreen().addPreference(row);
        return row;
    }

    private String title(CliProfile profile) {
        if (!CliProfile.WATTS.equals(profile.id)) return profile.name;
        return getString(profile.mode == LaunchMode.LOCAL ? R.string.cli_watts_local : R.string.cli_watts_remote);
    }

    private void edit(CliProfile profile, boolean adding) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        ScrollView scroll = (ScrollView) LayoutInflater.from(builder.getContext())
            .inflate(R.layout.dialog_cli_profile, null);
        LinearLayout form = (LinearLayout) scroll.getChildAt(0);

        boolean watts = CliProfile.WATTS.equals(profile.id);
        EditText name = profile.isBuiltIn() ? null : textField(form, R.string.cli_profile_name, profile.name, false);
        Spinner mode = spinner(form, R.string.cli_execution_mode,
            Arrays.asList(getString(R.string.cli_mode_remote), getString(R.string.cli_mode_local)));
        mode.setSelection(profile.mode == LaunchMode.LOCAL ? 1 : 0);
        mode.setEnabled(!watts);
        EditText executable = textField(form, R.string.cli_profile_executable, profile.executable, false);
        EditText arguments = textField(form, R.string.cli_profile_arguments,
            TextUtils.join("\n", profile.arguments), true);
        EditText directory = textField(form, R.string.cli_profile_directory, profile.directory, false);

        List<String> hosts = new ArrayList<>(mSettings.getHosts());
        String currentHost = profile.host == null ? "" : profile.host.toString();
        if (!currentHost.isEmpty() && !hosts.contains(currentHost)) hosts.add(currentHost);
        hosts.add(0, getString(R.string.cli_choose_host_on_launch));
        Spinner host = spinner(form, R.string.title_cli_select_host, hosts);
        host.setSelection(Math.max(0, hosts.indexOf(currentHost)));
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                host.setEnabled(position == 0);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        builder.setTitle(adding ? getString(R.string.cli_add_profile) : title(profile))
            .setView(scroll)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null);
        if (!adding && !profile.isBuiltIn())
            builder.setNeutralButton(R.string.cli_delete_profile, (dialog, which) -> confirmDelete(profile));

        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String argumentText = arguments.getText().toString();
            CliProfile updated = new CliProfile(profile.id, name == null ? profile.name : name.getText().toString().trim(),
                mode.getSelectedItemPosition() == 0 ? LaunchMode.CLOUD : LaunchMode.LOCAL,
                executable.getText().toString(), argumentText.isEmpty() ? Collections.emptyList() :
                    Arrays.asList(argumentText.split("\n", -1)), directory.getText().toString(),
                host.getSelectedItemPosition() <= 0 ? null : SshDestination.parse((String) host.getSelectedItem()));
            if (!mSettings.saveProfile(updated)) {
                new AlertDialog.Builder(requireContext()).setMessage(R.string.msg_cli_invalid_profile)
                    .setPositiveButton(android.R.string.ok, null).show();
                return;
            }
            dialog.dismiss();
            refresh();
        });
    }

    private void confirmDelete(CliProfile profile) {
        new AlertDialog.Builder(requireContext())
            .setMessage(getString(R.string.cli_confirm_delete, profile.name))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.cli_delete_profile, (dialog, which) -> {
                mSettings.deleteProfile(profile);
                refresh();
            }).show();
    }

    private EditText textField(LinearLayout form, int label, String value, boolean multiline) {
        EditText field = new EditText(form.getContext());
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
            (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        field.setSingleLine(!multiline);
        field.setText(value);
        addField(form, label, field);
        return field;
    }

    private Spinner spinner(LinearLayout form, int label, List<String> options) {
        Spinner field = new Spinner(form.getContext());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(form.getContext(), android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        field.setAdapter(adapter);
        addField(form, label, field);
        return field;
    }

    private void addField(LinearLayout form, int label, View field) {
        field.setId(View.generateViewId());
        TextView text = new TextView(form.getContext());
        text.setText(label);
        text.setLabelFor(field.getId());
        form.addView(text);
        form.addView(field);
    }
}
