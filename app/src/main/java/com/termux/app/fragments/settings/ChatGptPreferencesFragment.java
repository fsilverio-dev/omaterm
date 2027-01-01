package com.termux.app.fragments.settings;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.DrawableRes;
import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.termux.R;
import com.termux.app.chatgpt.ChatGptBookmarks;
import com.termux.app.chatgpt.ChatGptConversation;
import com.termux.app.chatgpt.ChatGptProject;
import com.termux.app.chatgpt.EmbeddedAssistant;

import java.util.List;

/** Manages the ChatGPT bookmarks. They are opened from the terminal, with Assistant. */
@Keep
public class ChatGptPreferencesFragment extends PreferenceFragmentCompat {

    static final String KEY_EMBEDDED = "chatgpt_embedded";
    static final String KEY_ADD_PROJECT = "chatgpt_add_project";
    static final String KEY_RESET = "chatgpt_reset";
    /** Followed by the id of the project or conversation. */
    static final String KEY_PROJECT_PREFIX = "chatgpt_project_";
    static final String KEY_CONVERSATION_PREFIX = "chatgpt_conversation_";
    static final String KEY_ADD_CONVERSATION_PREFIX = "chatgpt_add_conversation_";

    private static final String RESULT_CHANGED = "chatgpt_changed";

    /** Should be called by the dialogs. A recreated fragment also gets the result. */
    static void notifyChanged(@NonNull FragmentManager fragmentManager) {
        fragmentManager.setFragmentResult(RESULT_CHANGED, new Bundle());
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(getPreferenceManager().getContext()));
        refresh();
        getParentFragmentManager().setFragmentResultListener(RESULT_CHANGED, this, (key, result) -> refresh());
    }

    private void refresh() {
        PreferenceScreen screen = getPreferenceScreen();
        screen.removeAll();

        SwitchPreferenceCompat embedded = new SwitchPreferenceCompat(screen.getContext());
        embedded.setKey(KEY_EMBEDDED);
        embedded.setPersistent(false);
        embedded.setIconSpaceReserved(true);
        embedded.setTitle(R.string.assistant_embedded_title);
        embedded.setSummary(R.string.assistant_embedded_summary);
        embedded.setChecked(EmbeddedAssistant.isEnabled(requireContext()));
        embedded.setOnPreferenceChangeListener((preference, value) -> {
            EmbeddedAssistant.setEnabled(requireContext(), (Boolean) value);
            return true;
        });
        screen.addPreference(embedded);

        SwitchPreferenceCompat partialTab = new SwitchPreferenceCompat(screen.getContext());
        partialTab.setKey("chatgpt_partial_tab");
        partialTab.setPersistent(false);
        partialTab.setIconSpaceReserved(true);
        partialTab.setTitle(R.string.assistant_partial_tab_title);
        partialTab.setSummary(R.string.assistant_partial_tab_summary);
        partialTab.setChecked(EmbeddedAssistant.isPartialTabEnabled(requireContext()));
        partialTab.setOnPreferenceChangeListener((preference, value) -> {
            EmbeddedAssistant.setPartialTabEnabled(requireContext(), (Boolean) value);
            return true;
        });
        screen.addPreference(partialTab);

        ChatGptBookmarks bookmarks = new ChatGptBookmarks(requireContext());
        ChatGptProject unassigned = bookmarks.getUnassigned();
        addConversations(addCategory(screen, getString(R.string.chatgpt_no_project)), unassigned);
        List<ChatGptProject> projects = bookmarks.getProjects();
        for (ChatGptProject project : projects) addProject(screen, project);

        add(screen, KEY_ADD_PROJECT, R.drawable.ic_pref_add, getString(R.string.chatgpt_add_project),
            getString(R.string.chatgpt_add_project_summary),
            () -> ChatGptEditDialogFragment.showProject(getParentFragmentManager(), null));
        add(screen, KEY_RESET, R.drawable.ic_pref_reset, getString(R.string.chatgpt_reset),
            getString(R.string.chatgpt_reset_summary),
            () -> ChatGptRemoveDialogFragment.show(getParentFragmentManager(), null, null))
            .setEnabled(!projects.isEmpty() || !unassigned.conversations.isEmpty());
    }

    @NonNull
    private static PreferenceCategory addCategory(@NonNull PreferenceScreen screen, @NonNull String title) {
        PreferenceCategory category = new PreferenceCategory(screen.getContext());
        category.setPersistent(false);
        category.setIconSpaceReserved(true);
        category.setTitle(title);
        // Must be added before its preferences, since a group needs the preference manager.
        screen.addPreference(category);
        return category;
    }

    private void addProject(@NonNull PreferenceScreen screen, @NonNull ChatGptProject project) {
        PreferenceCategory category = addCategory(screen, project.name);
        add(category, KEY_PROJECT_PREFIX + project.id, R.drawable.ic_pref_project,
            getString(R.string.chatgpt_edit_project), null,
            () -> ChatGptEditDialogFragment.showProject(getParentFragmentManager(), project.id));
        addConversations(category, project);
    }

    private void addConversations(@NonNull PreferenceCategory category, @NonNull ChatGptProject project) {
        ChatGptConversation remembered = project.getRememberedConversation();
        for (ChatGptConversation conversation : project.conversations) {
            add(category, KEY_CONVERSATION_PREFIX + conversation.id, R.drawable.ic_shortcut_chatgpt, conversation.name,
                conversation == remembered ? getString(R.string.chatgpt_last_opened) : null,
                () -> ChatGptEditDialogFragment.showConversation(getParentFragmentManager(), project.id, conversation.id));
        }

        add(category, KEY_ADD_CONVERSATION_PREFIX + project.id, R.drawable.ic_pref_add,
            getString(R.string.chatgpt_add_conversation), null,
            () -> ChatGptEditDialogFragment.showConversation(getParentFragmentManager(), project.id, null));
    }

    @NonNull
    private static Preference add(@NonNull PreferenceGroup group, @NonNull String key, @DrawableRes int icon,
                                  @NonNull String title, @Nullable String summary, @NonNull Runnable action) {
        Context context = group.getContext();
        Preference preference = new Preference(context);
        preference.setKey(key);
        preference.setPersistent(false);
        preference.setIcon(icon);
        preference.setTitle(title);
        preference.setSummary(summary);
        preference.setOnPreferenceClickListener(p -> {
            action.run();
            return true;
        });
        group.addPreference(preference);
        return preference;
    }

}
