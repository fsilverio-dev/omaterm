package com.termux.app.terminal;

import android.app.Activity;

import androidx.annotation.NonNull;

import com.termux.R;

/** Starts ordinary ssh sessions, either to the remembered host or to one that is chosen. */
final class SshLauncher {

    private final Activity mActivity;
    private final LauncherSettings mSettings;
    private final SshRecovery mRecovery;
    private final SshHostPicker.Listener mConnector;

    /** The {@code connector} is called with the host to start a session for. */
    SshLauncher(@NonNull Activity activity, @NonNull LauncherSettings settings, @NonNull SshRecovery recovery,
                @NonNull SshHostPicker.Listener connector) {
        mActivity = activity;
        mSettings = settings;
        mRecovery = recovery;
        mConnector = connector;
    }

    /** Connect to the remembered host, or ask for one. */
    void open() {
        SshDestination host = mSettings.getDefaultSshHost();
        if (host == null)
            choose();
        else
            mRecovery.runIfHealthy(() -> mConnector.onHostSelected(host));
    }

    /** Ask for the host, even if there is a remembered one, which is kept unless another is remembered. */
    void choose() {
        mRecovery.runIfHealthy(() ->
            SshHostPicker.pick(mActivity, R.string.title_ssh_select_host, mSettings, mSettings.getDefaultSshHost(), false,
                (host, remember) -> {
                    if (remember) mSettings.setDefaultSshHost(host);
                    mConnector.onHostSelected(host);
                }));
    }

}
