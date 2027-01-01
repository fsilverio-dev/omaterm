package com.termux.app.chatgpt;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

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
        ArrayAdapter<AssistantProvider> rows = new ArrayAdapter<AssistantProvider>(requireContext(),
            android.R.layout.simple_list_item_1, android.R.id.text1, providers) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View row = super.getView(position, convertView, parent);
                TextView label = row.findViewById(android.R.id.text1);
                AssistantProvider provider = providers[position];
                label.setText(provider.title);
                label.setCompoundDrawablesRelativeWithIntrinsicBounds(provider.icon, 0, 0, 0);
                label.setCompoundDrawablePadding(Math.round(12 * getResources().getDisplayMetrics().density));
                return row;
            }
        };
        return new AlertDialog.Builder(requireContext())
            .setTitle(R.string.shortcut_assistant)
            .setAdapter(rows, (dialog, which) -> AssistantLauncher.open(requireActivity(), providers[which]))
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    }
}
