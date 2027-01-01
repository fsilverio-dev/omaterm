package com.termux.app.terminal;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.termux.R;

/**
 * The actions of the shortcut bar and the More menu. Which of them are shown, and in which order, is stored by
 * {@link NavigationSettings}, and {@link ShortcutBarController} runs them.
 *
 * The ids are stored, so they must not be changed or used for something else. They can differ from the labels: WATTS is
 * the provider of the CLI shortcut, and ChatGPT that of the Assistant.
 */
public enum NavigationAction {

    WATTS("watts", R.string.shortcut_cli, R.drawable.ic_shortcut_watts),
    SHELL("shell", R.string.shortcut_shell, R.drawable.ic_shortcut_shell),
    SSH("ssh", R.string.shortcut_ssh, R.drawable.ic_shortcut_ssh),
    SESSIONS("sessions", R.string.shortcut_sessions, R.drawable.ic_shortcut_sessions),
    CHATGPT("chatgpt", R.string.shortcut_assistant, R.drawable.ic_shortcut_chatgpt),
    /** Opens the same picker as a long press on the Assistant shortcut. */
    CHATGPT_CONVERSATIONS("chatgpt_conversations", R.string.action_assistant_conversations, R.drawable.ic_shortcut_chatgpt),

    RENAME_SESSION("rename_session", R.string.title_rename_session, R.drawable.ic_action_rename),
    RECOVERY_SESSION("recovery_session", R.string.action_new_failsafe_session, R.drawable.ic_action_recovery),
    /** The menu shows Hide extra keys instead while they are shown. */
    EXTRA_KEYS("extra_keys", R.string.action_show_extra_keys, R.drawable.ic_action_extra_keys),
    KEYBOARD("keyboard", R.string.action_toggle_soft_keyboard, R.drawable.ic_pref_keyboard),
    COPY_TRANSCRIPT("copy_transcript", R.string.action_copy_transcript, R.drawable.ic_action_copy),
    PASTE("paste", R.string.action_paste, R.drawable.ic_action_paste),
    ENTER("enter", R.string.action_enter, R.drawable.ic_action_enter),
    CLEAR("clear", R.string.action_clear, R.drawable.ic_action_clear),
    SELECT_URL("select_url", R.string.action_select_url, R.drawable.ic_action_link),
    SHARE_TRANSCRIPT("share_transcript", R.string.action_share_transcript, R.drawable.ic_action_share),
    AUTOFILL_USERNAME("autofill_username", R.string.action_autofill_username, R.drawable.ic_action_username),
    AUTOFILL_PASSWORD("autofill_password", R.string.action_autofill_password, R.drawable.ic_action_password),
    RESET_TERMINAL("reset_terminal", R.string.action_reset_terminal, R.drawable.ic_pref_reset),
    /** The menu also shows the process id. */
    KILL_PROCESS("kill_process", R.string.navigation_kill_process, R.drawable.ic_action_kill),
    KEEP_SCREEN_ON("keep_screen_on", R.string.action_toggle_keep_screen_on, R.drawable.ic_action_screen_on),
    HELP("help", R.string.action_open_help, R.drawable.ic_action_help),
    REPORT_ISSUE("report_issue", R.string.action_report_issue, R.drawable.ic_pref_debugging),

    /** Always the last one of the More menu, so it is not part of the stored configuration. */
    SETTINGS("settings", R.string.action_open_settings, R.drawable.ic_action_settings);

    private final String mId;
    private final int mTitle;
    private final int mIcon;

    NavigationAction(String id, @StringRes int title, @DrawableRes int icon) {
        mId = id;
        mTitle = title;
        mIcon = icon;
    }

    @NonNull
    public String getId() {
        return mId;
    }

    @StringRes
    public int getTitle() {
        return mTitle;
    }

    @DrawableRes
    public int getIcon() {
        return mIcon;
    }

    /** Get the action for {@code id}, or {@code null} if it is not known. */
    @Nullable
    public static NavigationAction of(@Nullable String id) {
        for (NavigationAction action : values())
            if (action.mId.equals(id)) return action;
        return null;
    }

}
