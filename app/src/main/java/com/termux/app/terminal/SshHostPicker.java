package com.termux.app.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.termux.interact.TextInputDialogUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Dialogs for choosing a ssh host, used by the ssh and WATTS shortcuts and the settings. */
public final class SshHostPicker {

    public interface Listener {
        void onHostSelected(@NonNull SshDestination host);
    }

    interface PickListener {
        void onHostPicked(@NonNull SshDestination host, boolean remember);
    }

    private SshHostPicker() {}

    /** Returns whether {@code sshExecutable} can be run, and otherwise explains how to install it. */
    static boolean checkInstalled(@NonNull Activity activity, @NonNull File sshExecutable) {
        if (WattsCommand.isRunnable(sshExecutable)) return true;

        new AlertDialog.Builder(activity)
            .setTitle(R.string.title_ssh_not_installed)
            .setMessage(R.string.msg_ssh_not_installed)
            .setPositiveButton(android.R.string.ok, null)
            .show();
        return false;
    }

    /**
     * Choose one of the known hosts by tapping it, or enter another one, which is saved.
     *
     * @param defaultHost The remembered host, which is marked in the list.
     * @param remember Whether remembering the selection is initially checked.
     */
    static void pick(@NonNull Activity activity, @StringRes int title, @NonNull LauncherSettings settings,
                     @Nullable SshDestination defaultHost, boolean remember, @NonNull PickListener listener) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        LayoutInflater inflater = LayoutInflater.from(builder.getContext());
        View view = inflater.inflate(R.layout.dialog_ssh_hosts, null);
        CheckBox rememberView = view.findViewById(R.id.ssh_hosts_remember);
        rememberView.setChecked(remember);

        AlertDialog dialog = builder
            .setTitle(title)
            .setView(view)
            .setPositiveButton(R.string.action_ssh_enter_host, (d, which) ->
                enter(activity, R.string.action_ssh_connect, null, host -> {
                    // Always, so that it is in the list the next time. Remembering only skips the list.
                    settings.saveHostIfUnknown(host);
                    listener.onHostPicked(host, rememberView.isChecked());
                }))
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.action_ssh_manage_hosts, (d, which) -> ActivityUtils.startActivity(activity,
                SettingsActivity.newInstance(activity, SettingsActivity.PAGE_SSH)))
            .create();

        ViewGroup list = view.findViewById(R.id.ssh_hosts_list);
        List<String> configHosts = settings.getConfigHosts();
        for (String name : settings.getHosts()) {
            SshDestination host = SshDestination.parse(name);
            if (host == null) continue;

            boolean isDefault = defaultHost != null && name.equals(defaultHost.toString());
            View row = inflater.inflate(R.layout.item_ssh_host, list, false);
            ((TextView) row.findViewById(R.id.ssh_host_title)).setText(host.getHost());
            ((TextView) row.findViewById(R.id.ssh_host_summary)).setText(
                getDetails(activity, host, configHosts.contains(name), isDefault));
            row.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onHostPicked(host, rememberView.isChecked());
            });
            list.addView(row);
        }
        view.findViewById(R.id.ssh_hosts_empty).setVisibility(list.getChildCount() == 0 ? View.VISIBLE : View.GONE);
        dialog.show();
    }

    /** Describe how {@code host} is connected to. Only what is known is shown, since ssh chooses the rest. */
    @NonNull
    private static String getDetails(@NonNull Context context, @NonNull SshDestination host, boolean isConfigHost,
                                     boolean isDefault) {
        List<String> details = new ArrayList<>();
        if (host.getUser() != null) details.add(context.getString(R.string.ssh_host_user, host.getUser()));
        if (host.getPort() != null) details.add(context.getString(R.string.ssh_host_port, host.getPort()));
        if (isConfigHost)
            details.add(context.getString(R.string.ssh_host_from_config));
        else if (details.isEmpty())
            details.add(context.getString(R.string.ssh_host_saved));
        if (isDefault) details.add(context.getString(R.string.ssh_host_default));
        return TextUtils.join(" · ", details);
    }

    /** Enter a host. The dialog is shown again until the host is valid, or it is cancelled. */
    public static void enter(@NonNull Activity activity, @StringRes int positiveButton,
                             @Nullable String initialText, @NonNull Listener listener) {
        TextInputDialogUtils.textInput(activity, R.string.title_ssh_enter_host, initialText, positiveButton,
            text -> onInput(activity, positiveButton, text, listener), -1, null, -1, null, null);
    }

    private static void onInput(@NonNull Activity activity, @StringRes int positiveButton,
                                @NonNull String input, @NonNull Listener listener) {
        SshDestination host = SshDestination.parse(input);
        if (host == null) {
            Toast.makeText(activity, R.string.error_ssh_invalid_host, Toast.LENGTH_LONG).show();
            enter(activity, positiveButton, input, listener);
            return;
        }
        listener.onHostSelected(host);
    }

}
