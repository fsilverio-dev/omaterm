package com.termux.app.fragments.settings;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.termux.R;
import com.termux.app.chatgpt.ChatGptBookmarks;

/** Asks before a conversation, a project with its conversations, or all bookmarks are removed. */
@Keep
public class ChatGptRemoveDialogFragment extends DialogFragment {

    static final String TAG = "chatgpt_remove";
    private static final String ARG_PROJECT = "project";
    private static final String ARG_CONVERSATION = "conversation";

    /**
     * @param projectId The project, or {@code null} for all bookmarks.
     * @param conversationId The conversation, or {@code null} for the whole project.
     */
    static void show(@NonNull FragmentManager fragmentManager, @Nullable String projectId, @Nullable String conversationId) {
        if (fragmentManager.isStateSaved() || fragmentManager.findFragmentByTag(TAG) != null) return;
        Bundle arguments = new Bundle();
        arguments.putString(ARG_PROJECT, projectId);
        arguments.putString(ARG_CONVERSATION, conversationId);
        ChatGptRemoveDialogFragment fragment = new ChatGptRemoveDialogFragment();
        fragment.setArguments(arguments);
        fragment.showNow(fragmentManager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        String projectId = requireArguments().getString(ARG_PROJECT);
        String conversationId = requireArguments().getString(ARG_CONVERSATION);
        int title = projectId == null ? R.string.title_chatgpt_reset :
            conversationId == null ? R.string.title_chatgpt_remove_project : R.string.title_chatgpt_remove_conversation;

        return new AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setMessage(R.string.msg_chatgpt_remove)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_chatgpt_remove, (dialog, which) -> {
                ChatGptBookmarks bookmarks = new ChatGptBookmarks(requireContext());
                if (projectId == null) bookmarks.reset();
                else if (conversationId == null) bookmarks.removeProject(projectId);
                else bookmarks.removeConversation(projectId, conversationId);
                ChatGptPreferencesFragment.notifyChanged(getParentFragmentManager());
            })
            .create();
    }

}
