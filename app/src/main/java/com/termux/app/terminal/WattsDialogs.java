package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.shared.activity.ActivityUtils;

import java.io.File;

/** The dialogs of the {@link WattsLauncher}. */
final class WattsDialogs {

    interface ChooserListener {
        void onSelected(@NonNull LaunchMode mode, boolean remember);
    }

    private WattsDialogs() {}

    static void showChooser(@NonNull Activity activity, @NonNull String cloudSummary, @NonNull String localSummary,
                            boolean localAvailable, @NonNull ChooserListener listener) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        View view = LayoutInflater.from(builder.getContext()).inflate(R.layout.dialog_watts_launcher, null);
        AlertDialog dialog = builder
            .setTitle(R.string.title_watts_launcher)
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.action_open_settings, (d, which) -> openSettings(activity))
            .create();

        CheckBox remember = view.findViewById(R.id.watts_launcher_remember);
        ((TextView) view.findViewById(R.id.watts_launcher_cloud_summary)).setText(cloudSummary);
        ((TextView) view.findViewById(R.id.watts_launcher_local_summary)).setText(localSummary);
        view.findViewById(R.id.watts_launcher_cloud).setOnClickListener(v -> {
            dialog.dismiss();
            listener.onSelected(LaunchMode.CLOUD, remember.isChecked());
        });
        View local = view.findViewById(R.id.watts_launcher_local);
        if (localAvailable) {
            local.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onSelected(LaunchMode.LOCAL, remember.isChecked());
            });
        } else {
            local.setEnabled(false);
            local.setClickable(false);
            local.setFocusable(false);
            local.setAlpha(0.6f);
        }
        dialog.show();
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
        ActivityUtils.startActivity(activity, SettingsActivity.newInstance(activity, SettingsActivity.PAGE_WATTS));
    }

}
