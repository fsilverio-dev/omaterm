package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.shared.activity.ActivityUtils;

import java.io.File;
import java.util.List;

/** The dialogs of the {@link CliLauncher}. */
final class CliDialogs {

    private CliDialogs() {}

    interface ProfileListener {
        void onSelected(CliProfile profile, boolean remember);
    }

    private static String remoteSummary(Activity activity, CliProfile profile, boolean chooseHost) {
        return profile.host == null ? activity.getString(R.string.msg_watts_cloud_no_host) :
            activity.getString(chooseHost ? R.string.msg_watts_cloud_change_host : R.string.msg_watts_cloud_host,
                profile.host.toString());
    }

    static void showProfiles(Activity activity, List<CliProfile> profiles, boolean chooseHost, ProfileListener listener) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        View view = LayoutInflater.from(builder.getContext()).inflate(R.layout.dialog_watts_launcher, null);
        AlertDialog dialog = builder
            .setTitle(R.string.title_watts_launcher)
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.action_open_settings, (d, which) -> openSettings(activity))
            .create();

        CheckBox remember = view.findViewById(R.id.watts_launcher_remember);
        ViewGroup rows = view.findViewById(R.id.cli_profile_rows);
        for (CliProfile profile : profiles) {
            boolean local = profile.mode == LaunchMode.LOCAL;
            boolean available = !local || profile.isLocalAvailable();
            String summary = local ? activity.getString(available ? R.string.msg_watts_local :
                R.string.msg_watts_local_not_found) : remoteSummary(activity, profile, chooseHost);
            View row;
            if (CliProfile.WATTS.equals(profile.id)) {
                row = view.findViewById(local ? R.id.watts_launcher_local : R.id.watts_launcher_cloud);
                ((TextView) row.findViewById(local ? R.id.watts_launcher_local_summary :
                    R.id.watts_launcher_cloud_summary)).setText(summary);
            } else {
                row = LayoutInflater.from(builder.getContext()).inflate(R.layout.item_ssh_host, rows, false);
                ((ImageView) row.findViewById(R.id.ssh_host_icon)).setImageResource(
                    local ? R.drawable.ic_watts_local : R.drawable.ic_watts_cloud);
                ((TextView) row.findViewById(R.id.ssh_host_title)).setText(profile.name);
                ((TextView) row.findViewById(R.id.ssh_host_summary)).setText(summary);
                rows.addView(row);
            }
            configureRow(row, available, () -> {
                dialog.dismiss();
                listener.onSelected(profile, remember.isChecked());
            });
        }
        dialog.show();
    }

    private static void configureRow(View row, boolean available, Runnable select) {
        if (available) {
            row.setOnClickListener(v -> select.run());
        } else {
            row.setEnabled(false);
            row.setClickable(false);
            row.setFocusable(false);
            row.setAlpha(0.6f);
        }
    }

    static void showLocalUnavailable(@NonNull Activity activity, @NonNull File executable, @NonNull Runnable openShell) {
        new AlertDialog.Builder(activity)
            .setTitle(R.string.title_watts_not_configured)
            .setMessage(activity.getString(R.string.msg_watts_not_configured, executable.getPath(),
                LauncherSettings.KEY_WATTS_CLI_PATH))
            .setPositiveButton(R.string.action_open_shell, (dialog, which) -> openShell.run())
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.action_open_settings, (dialog, which) -> openSettings(activity))
            .show();
    }

    static void showError(@NonNull Activity activity, @StringRes int title, @NonNull String message) {
        new AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.action_open_settings, (dialog, which) -> openSettings(activity))
            .show();
    }

    private static void openSettings(@NonNull Activity activity) {
        ActivityUtils.startActivity(activity, SettingsActivity.newInstance(activity, SettingsActivity.PAGE_CLI));
    }

}
