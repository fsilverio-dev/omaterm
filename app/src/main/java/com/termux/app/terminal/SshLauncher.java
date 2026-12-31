package com.termux.app.terminal;

import android.app.Activity;

import androidx.annotation.NonNull;

import com.termux.R;

import java.io.File;

/** Starts ordinary ssh sessions, either to the remembered host or to one that is chosen. */
final class SshLauncher {

    private final Activity mActivity;
    private final LauncherSettings mSettings;
    private final File mSshExecutable;
    private final SshHostPicker.Listener mConnector;

    /** The {@code connector} is called with the host to start a session for. */
    SshLauncher(@NonNull Activity activity, @NonNull LauncherSettings settings, @NonNull File sshExecutable,
                @NonNull SshHostPicker.Listener connector) {
        mActivity = activity;
        mSettings = settings;
        mSshExecutable = sshExecutable;
        mConnector = connector;
    }

    /** Connect to the remembered host, or ask for one. */
    void open() {
        SshDestination host = mSettings.getDefaultSshHost();
        if (host == null)
            choose();
        else if (SshHostPicker.checkInstalled(mActivity, mSshExecutable))
            mConnector.onHostSelected(host);
    }

    /** Ask for the host, even if there is a remembered one, which is kept unless another is remembered. */
    void choose() {
        if (!SshHostPicker.checkInstalled(mActivity, mSshExecutable)) return;

        SshHostPicker.pick(mActivity, R.string.title_ssh_select_host, mSettings, mSettings.getDefaultSshHost(), false,
            (host, remember) -> {
                if (remember) {
                    mSettings.saveHostIfUnknown(host);
                    mSettings.setDefaultSshHost(host);
                }
                mConnector.onHostSelected(host);
            });
    }

}
