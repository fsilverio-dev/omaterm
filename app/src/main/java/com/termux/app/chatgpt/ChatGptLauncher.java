package com.termux.app.chatgpt;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.FragmentActivity;

import com.termux.R;
import com.termux.shared.logger.Logger;

/**
 * Archived bookmark launcher. Opens bookmarks in a Custom Tab, which belongs to the browser of the user, including its sign-in and storage. Nothing
 * is loaded before the user opens a bookmark, and there is no connection to the browser service.
 *
 * The tab is started in the task of the activity without changing any terminal session, so closing it returns to the
 * terminal.
 */
public final class ChatGptLauncher {

    private static final String LOG_TAG = "ChatGptLauncher";

    private static final LaunchGuard sLaunchGuard = new LaunchGuard();

    private ChatGptLauncher() {}

    /** Whether a tab is being opened or is shown over the activity that opened it. */
    static boolean isLaunching() {
        return sLaunchGuard.isActive();
    }

    @VisibleForTesting
    static void resetForTests() {
        sLaunchGuard.release();
    }

    /** Reopen the last selected destination, or offer the picker if there is no valid selection. */
    public static void openLastOrChoose(@NonNull FragmentActivity activity) {
        if (isLaunching()) return;
        ChatGptBookmarks bookmarks = new ChatGptBookmarks(activity);
        String page = bookmarks.getLastPage();
        if (page != null) {
            String projectId = page.isEmpty() ? null : page;
            if (getUrl(activity, projectId, null) != null) {
                openBookmark(activity, projectId, null);
                return;
            }
        } else {
            ChatGptProject project = bookmarks.getLastProject();
            ChatGptConversation conversation = project == null ? null : project.getRememberedConversation();
            if (conversation != null && ChatGptUrl.parseConversation(conversation.url) != null) {
                openBookmark(activity, project.id, conversation.id);
                return;
            }
        }
        ChatGptPickerDialogFragment.show(activity);
    }

    /**
     * Open a conversation, and remember it. If there is no suitable browser, offer to use an ordinary browser window.
     *
     * @param projectId The project, or {@code null} for the start page of ChatGPT.
     * @param conversationId The conversation, or {@code null} for the page of the project.
     */
    public static void open(@NonNull FragmentActivity activity, @Nullable String projectId, @Nullable String conversationId) {
        openBookmark(activity, projectId, conversationId);
    }

    private static void openBookmark(FragmentActivity activity, String projectId, String conversationId) {
        if (isLaunching()) return;

        String url = getUrl(activity, projectId, conversationId);
        if (url == null) {
            showUnavailable(activity);
            return;
        }
        ChatGptBookmarks bookmarks = new ChatGptBookmarks(activity);
        if (projectId != null && conversationId != null)
            bookmarks.rememberConversation(projectId, conversationId);
        else
            bookmarks.rememberPage(projectId);

        openTab(activity, projectId, conversationId);
    }

    /** Like {@link #open}, but always in a Custom Tab. */
    static void openTab(@NonNull FragmentActivity activity, @Nullable String projectId, @Nullable String conversationId) {
        if (isLaunching()) return;

        String url = getUrl(activity, projectId, conversationId);
        if (url == null) {
            showUnavailable(activity);
            return;
        }
        String browser = findCustomTabsBrowser(activity);
        if (browser == null || !start(activity, createCustomTabIntent(activity, url, browser)))
            ChatGptFallbackDialogFragment.show(activity, projectId, conversationId);
    }

    /** Like {@link #openTab}, but opens the start page if the bookmark was removed, so that there is always a way out. */
    static void openTabOrHome(@NonNull FragmentActivity activity, @Nullable String projectId, @Nullable String conversationId) {
        if (getUrl(activity, projectId, conversationId) == null) openTab(activity, null, null);
        else openTab(activity, projectId, conversationId);
    }

    /** Like {@link #open}, but in an ordinary browser window, which the user has chosen explicitly. */
    static void openInBrowser(@NonNull FragmentActivity activity, @Nullable String projectId, @Nullable String conversationId) {
        if (isLaunching()) return;

        String url = getUrl(activity, projectId, conversationId);
        if (url == null)
            showUnavailable(activity);
        else if (!start(activity, AssistantLauncher.createBrowserIntent(url)))
            Toast.makeText(activity, R.string.error_chatgpt_no_browser, Toast.LENGTH_LONG).show();
    }

    private static void showUnavailable(@NonNull Context context) {
        Toast.makeText(context, R.string.error_chatgpt_bookmark_unavailable, Toast.LENGTH_LONG).show();
    }

    /**
     * Get the URL of a bookmark, or of the start page if there is no project. A bookmark is validated again, since only
     * the current rules decide what can be opened.
     */
    @Nullable
    static String getUrl(@NonNull Context context, @Nullable String projectId, @Nullable String conversationId) {
        if (projectId == null) return ChatGptUrl.HOME;
        ChatGptProject project = new ChatGptBookmarks(context).getProject(projectId);
        if (project == null) return null;
        if (conversationId == null) return ChatGptUrl.parseProject(project.url);
        ChatGptConversation conversation = project.getConversation(conversationId);
        return conversation == null ? null : ChatGptUrl.parseConversation(conversation.url);
    }

    private static boolean start(@NonNull FragmentActivity activity, @NonNull Intent intent) {
        sLaunchGuard.start(activity);
        try {
            activity.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            sLaunchGuard.release();
            // The message contains the private URL.
            Logger.logError(LOG_TAG, "Failed to open the browser: " + e.getClass().getSimpleName());
            return false;
        }
    }



    static boolean hasBrowser(Context context) {
        return AssistantLauncher.hasBrowser(context);
    }

    static String findCustomTabsBrowser(Context context) {
        return AssistantLauncher.findCustomTabsBrowser(context);
    }

    static Intent createCustomTabIntent(Context context, String url, String browser) {
        return AssistantLauncher.createCustomTabIntent(context, url, browser);
    }
}
