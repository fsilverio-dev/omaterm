package com.termux.app.fragments.settings;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.termux.R;
import com.termux.app.update.UpdateManager;

/** Asks before the package installer is opened, since the update ends all sessions. The installer asks again. */
@Keep
public class InstallUpdateDialogFragment extends DialogFragment {

    static final String TAG = "install_update";
    private static final String ARG_VERSION = "version";

    @NonNull
    static InstallUpdateDialogFragment newInstance(@NonNull String version) {
        Bundle arguments = new Bundle();
        arguments.putString(ARG_VERSION, version);
        InstallUpdateDialogFragment fragment = new InstallUpdateDialogFragment();
        fragment.setArguments(arguments);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        return new AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.title_update_install, requireArguments().getString(ARG_VERSION)))
            .setMessage(R.string.msg_update_install)
            .setNegativeButton(android.R.string.cancel, null)
            // Does nothing if the process was restarted, which forgets the download.
            .setPositiveButton(R.string.action_update_install, (dialog, which) ->
                UpdateManager.getInstance(requireContext()).requestInstall())
            .create();
    }

}
