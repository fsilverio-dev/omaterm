package com.termux.app.chatgpt;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.termux.R;

/** Explains that a bookmark could not be opened in a Custom Tab, and offers an ordinary browser if there is one. */
@Keep
public class ChatGptFallbackDialogFragment extends DialogFragment {

    static final String TAG = "chatgpt_fallback";
    private static final String ARG_PROJECT = "project";
    private static final String ARG_CONVERSATION = "conversation";

    static void show(@NonNull FragmentActivity activity, @NonNull String projectId, @Nullable String conversationId) {
        FragmentManager fragmentManager = activity.getSupportFragmentManager();
        if (fragmentManager.isStateSaved() || fragmentManager.findFragmentByTag(TAG) != null) return;

        // Contains the ids instead of the private URL.
        Bundle arguments = new Bundle();
        arguments.putString(ARG_PROJECT, projectId);
        arguments.putString(ARG_CONVERSATION, conversationId);
        ChatGptFallbackDialogFragment fragment = new ChatGptFallbackDialogFragment();
        fragment.setArguments(arguments);
        fragment.showNow(fragmentManager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext())
            .setTitle(R.string.title_chatgpt_custom_tab_unavailable);
        if (!ChatGptLauncher.hasBrowser(requireContext())) {
            return builder.setMessage(R.string.error_chatgpt_no_browser)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        }

        return builder.setMessage(R.string.msg_chatgpt_custom_tab_unavailable)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_chatgpt_open_browser, (dialog, which) -> {
                String projectId = requireArguments().getString(ARG_PROJECT);
                if (projectId != null)
                    ChatGptLauncher.openInBrowser(requireActivity(), projectId, requireArguments().getString(ARG_CONVERSATION));
            })
            .create();
    }

}
