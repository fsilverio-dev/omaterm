package com.termux.app.chatgpt;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.chatgpt.ChatGptProject.LocationType;
import com.termux.shared.activity.ActivityUtils;

import java.util.List;

/**
 * Lists the start page of ChatGPT, the last conversation, and all projects with their conversations. A tap opens one.
 * Also leads to the settings, for managing them.
 */
@Keep
public class ChatGptPickerDialogFragment extends DialogFragment {

    static final String TAG = "chatgpt_picker";
    static final int PAGE_SIZE = 5;

    private static final String STATE_PROJECT = "project";
    private static final String STATE_SHOWN = "shown";

    /** The project whose conversations are listed. None is selected by default. */
    private String mSelectedProjectId;
    private int mShown = PAGE_SIZE;

    public static void show(@NonNull FragmentActivity activity) {
        FragmentManager fragmentManager = activity.getSupportFragmentManager();
        // Ignore a second tap before the dialog or browser is shown.
        if (ChatGptLauncher.isLaunching() || fragmentManager.isStateSaved() ||
            fragmentManager.findFragmentByTag(TAG) != null) return;
        new ChatGptPickerDialogFragment().showNow(fragmentManager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        LayoutInflater inflater = LayoutInflater.from(builder.getContext());
        View view = inflater.inflate(R.layout.dialog_chatgpt_picker, null);
        if (savedInstanceState != null) {
            mSelectedProjectId = savedInstanceState.getString(STATE_PROJECT);
            mShown = savedInstanceState.getInt(STATE_SHOWN, PAGE_SIZE);
        }
        fillList(inflater, view);

        return builder
            .setTitle(R.string.chatgpt)
            .setIcon(R.drawable.ic_shortcut_chatgpt)
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.action_chatgpt_manage, (dialog, which) -> ActivityUtils.startActivity(
                requireContext(), SettingsActivity.newInstance(requireContext(), SettingsActivity.PAGE_CHATGPT)))
            .create();
    }

    private void fillList(@NonNull LayoutInflater inflater, @NonNull View view) {
        ChatGptBookmarks bookmarks = new ChatGptBookmarks(requireContext());
        ViewGroup list = view.findViewById(R.id.chatgpt_list);
        list.removeAllViews();
        addRow(inflater, list, R.drawable.ic_shortcut_chatgpt, getString(R.string.action_chatgpt_open),
            getString(R.string.chatgpt_open_summary), null, null);

        ChatGptProject lastProject = bookmarks.getLastProject();
        ChatGptConversation lastConversation = lastProject == null ? null : lastProject.getRememberedConversation();
        if (lastConversation != null) {
            addRow(inflater, list, R.drawable.ic_shortcut_chatgpt,
                getString(R.string.chatgpt_continue, lastConversation.name), lastProject.name,
                lastProject.id, lastConversation.id);
        }

        List<ChatGptProject> projects = bookmarks.getProjects();
        for (ChatGptProject project : projects) {
            View header = addHeader(inflater, list, project);
            header.setOnClickListener(v -> {
                mSelectedProjectId = project.id.equals(mSelectedProjectId) ? null : project.id;
                mShown = PAGE_SIZE;
                fillList(inflater, view);
            });
            if (!project.id.equals(mSelectedProjectId)) continue;

            if (project.url != null)
                addRow(inflater, list, R.drawable.ic_pref_project, getString(R.string.chatgpt_project_page), null, project.id, null);
            ChatGptConversation remembered = project.getRememberedConversation();
            int count = Math.min(mShown, project.conversations.size());
            for (ChatGptConversation conversation : project.conversations.subList(0, count)) {
                addRow(inflater, list, R.drawable.ic_shortcut_chatgpt, conversation.name,
                    conversation == remembered ? getString(R.string.chatgpt_last_opened) : null, project.id, conversation.id);
            }
            if (count < project.conversations.size()) {
                View more = inflate(inflater, list, R.drawable.ic_pref_add, getString(R.string.chatgpt_load_more), null);
                more.setOnClickListener(v -> {
                    mShown += PAGE_SIZE;
                    fillList(inflater, view);
                });
            }
        }
        view.findViewById(R.id.chatgpt_empty).setVisibility(projects.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static void setTextOrHide(@NonNull TextView view, @Nullable String text) {
        view.setText(text);
        view.setVisibility(text == null ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PROJECT, mSelectedProjectId);
        outState.putInt(STATE_SHOWN, mShown);
    }

    private View addHeader(@NonNull LayoutInflater inflater, @NonNull ViewGroup list, @NonNull ChatGptProject project) {
        View header = inflater.inflate(R.layout.item_chatgpt_project, list, false);
        TextView name = header.findViewById(R.id.chatgpt_project_name);
        name.setText(project.name);
        ViewCompat.setAccessibilityHeading(name, true);

        String location = null;
        if (project.locationType != LocationType.NONE)
            location = getString(project.locationType == LocationType.LOCAL ?
                R.string.chatgpt_location_local_summary : R.string.chatgpt_location_remote_summary, project.location);
        else if (project.url == null && project.conversations.isEmpty())
            location = getString(R.string.chatgpt_no_conversations);
        setTextOrHide(header.findViewById(R.id.chatgpt_project_summary), location);
        list.addView(header);
        return header;
    }

    private void addRow(@NonNull LayoutInflater inflater, @NonNull ViewGroup list, @DrawableRes int icon,
                        @NonNull String title, @Nullable String summary, @Nullable String projectId,
                        @Nullable String conversationId) {
        View row = inflate(inflater, list, icon, title, summary);
        row.setOnClickListener(v -> {
            FragmentActivity activity = getActivity();
            // Already dismissed by another tap.
            if (activity == null) return;
            dismissAllowingStateLoss();
            ChatGptLauncher.open(activity, projectId, conversationId);
        });
    }

    private View inflate(@NonNull LayoutInflater inflater, @NonNull ViewGroup list, @DrawableRes int icon,
                         @NonNull String title, @Nullable String summary) {
        View row = inflater.inflate(R.layout.item_chatgpt_link, list, false);
        ((ImageView) row.findViewById(R.id.chatgpt_link_icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.chatgpt_link_title)).setText(title);
        setTextOrHide(row.findViewById(R.id.chatgpt_link_summary), summary);
        list.addView(row);
        return row;
    }

}
