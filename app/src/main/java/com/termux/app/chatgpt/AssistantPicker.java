package com.termux.app.chatgpt;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;

import com.termux.R;

public final class AssistantPicker extends DialogFragment {
    static final String TAG = "assistant_provider_picker";

    public static void show(FragmentActivity activity) {
        androidx.fragment.app.FragmentManager manager = activity.getSupportFragmentManager();
        if (!manager.isStateSaved() && manager.findFragmentByTag(TAG) == null)
            new AssistantPicker().showNow(manager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AssistantProvider[] providers = AssistantProvider.values();
        String[] titles = new String[providers.length];
        for (int i = 0; i < providers.length; i++) titles[i] = providers[i].title;
        return new AlertDialog.Builder(requireContext())
            .setTitle(R.string.shortcut_assistant)
            .setItems(titles, (dialog, which) -> AssistantLauncher.open(requireActivity(), providers[which]))
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    }
}
