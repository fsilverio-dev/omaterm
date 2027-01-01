package com.termux.app.fragments.settings;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.termux.R;
import com.termux.app.chatgpt.ChatGptBookmarks;
import com.termux.app.chatgpt.ChatGptConversation;
import com.termux.app.chatgpt.ChatGptProject;
import com.termux.app.chatgpt.ChatGptUrl;

/**
 * Adds or edits a project or conversation. It stays open until the input is valid. Android restores the input if the
 * activity is recreated.
 */
@Keep
public class ChatGptEditDialogFragment extends DialogFragment {

    static final String TAG = "chatgpt_edit";
    private static final String ARG_IS_PROJECT = "is_project";
    private static final String ARG_PROJECT = "project";
    private static final String ARG_CONVERSATION = "conversation";

    private View mView;

    /** Edit a project, or add one if {@code projectId} is {@code null}. */
    static void showProject(@NonNull FragmentManager fragmentManager, @Nullable String projectId) {
        show(fragmentManager, true, projectId, null);
    }

    /** Edit a conversation, or add one if {@code conversationId} is {@code null}. */
    static void showConversation(@NonNull FragmentManager fragmentManager, @NonNull String projectId,
                                 @Nullable String conversationId) {
        show(fragmentManager, false, projectId, conversationId);
    }

    private static void show(@NonNull FragmentManager fragmentManager, boolean isProject, @Nullable String projectId,
                             @Nullable String conversationId) {
        // Ignore a second tap before the dialog is shown.
        if (fragmentManager.isStateSaved() || fragmentManager.findFragmentByTag(TAG) != null) return;
        Bundle arguments = new Bundle();
        arguments.putBoolean(ARG_IS_PROJECT, isProject);
        arguments.putString(ARG_PROJECT, projectId);
        arguments.putString(ARG_CONVERSATION, conversationId);
        ChatGptEditDialogFragment fragment = new ChatGptEditDialogFragment();
        fragment.setArguments(arguments);
        fragment.showNow(fragmentManager, TAG);
    }

    private boolean isProject() {
        return requireArguments().getBoolean(ARG_IS_PROJECT);
    }

    @Nullable
    private String getProjectId() {
        return requireArguments().getString(ARG_PROJECT);
    }

    @Nullable
    private String getConversationId() {
        return requireArguments().getString(ARG_CONVERSATION);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        mView = LayoutInflater.from(builder.getContext()).inflate(
            isProject() ? R.layout.dialog_chatgpt_project : R.layout.dialog_chatgpt_conversation, null);

        ChatGptProject project = new ChatGptBookmarks(requireContext()).getProject(getProjectId());
        boolean isNew;
        if (isProject()) {
            isNew = getProjectId() == null;
            showProject(project);
        } else {
            isNew = getConversationId() == null;
            ChatGptConversation conversation = project == null ? null : project.getConversation(getConversationId());
            if (conversation != null) {
                getField(R.id.chatgpt_edit_name).setText(conversation.name);
                getField(R.id.chatgpt_edit_url).setText(conversation.url);
            }
        }

        builder.setTitle(getTitle(isNew))
            .setView(mView)
            .setNegativeButton(android.R.string.cancel, null)
            // Replaced in onStart(), since this one would always close the dialog.
            .setPositiveButton(R.string.action_chatgpt_save, null);
        if (!isNew) {
            builder.setNeutralButton(R.string.action_chatgpt_remove, (dialog, which) ->
                ChatGptRemoveDialogFragment.show(getParentFragmentManager(), getProjectId(), getConversationId()));
        }
        return builder.create();
    }

    @StringRes
    private int getTitle(boolean isNew) {
        if (isProject()) return isNew ? R.string.title_chatgpt_add_project : R.string.title_chatgpt_edit_project;
        return isNew ? R.string.title_chatgpt_add_conversation : R.string.title_chatgpt_edit_conversation;
    }

    private void showProject(@Nullable ChatGptProject project) {
        if (project == null) return;
        getField(R.id.chatgpt_edit_name).setText(project.name);
        getField(R.id.chatgpt_edit_url).setText(project.url);
    }

    @Override
    public void onStart() {
        super.onStart();
        ((AlertDialog) requireDialog()).getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save());
    }

    @NonNull
    private EditText getField(int id) {
        return mView.findViewById(id);
    }

    @NonNull
    private String getText(@NonNull EditText field) {
        return field.getText().toString();
    }

    /** Show an error if {@code isValid} is {@code false}, which is returned. */
    private boolean check(boolean isValid, @NonNull EditText field, @StringRes int error) {
        field.setError(isValid ? null : getString(error));
        if (!isValid) field.requestFocus();
        return isValid;
    }

    private void save() {
        EditText name = getField(R.id.chatgpt_edit_name);
        EditText url = getField(R.id.chatgpt_edit_url);
        if (!check(ChatGptBookmarks.isValidText(getText(name)), name, R.string.error_chatgpt_invalid_name)) return;

        ChatGptBookmarks bookmarks = new ChatGptBookmarks(requireContext());
        String projectId = getProjectId();
        if (isProject()) {
            // A new one needs a link. Older ones without one can still be renamed.
            ChatGptProject project = bookmarks.getProject(projectId);
            boolean isOptional = project != null && project.url == null && getText(url).trim().isEmpty();
            if (!check(isOptional || ChatGptUrl.parseProject(getText(url)) != null, url,
                R.string.error_chatgpt_invalid_project_url)) return;
            bookmarks.saveProject(projectId, getText(name), getText(url));
        } else {
            if (!check(ChatGptUrl.parseConversation(getText(url)) != null, url,
                R.string.error_chatgpt_invalid_conversation_url)) return;
            if (projectId != null)
                bookmarks.saveConversation(projectId, getConversationId(), getText(name), getText(url));
        }

        ChatGptPreferencesFragment.notifyChanged(getParentFragmentManager());
        dismiss();
    }

}
