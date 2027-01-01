package com.termux.app.chatgpt;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.browser.customtabs.CustomTabColorSchemeParams;
import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.fragment.app.FragmentActivity;

import com.termux.R;
import com.termux.app.theme.ThemeManager;
import com.termux.shared.logger.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * Opens bookmarks in a Custom Tab, which belongs to the browser of the user, including its sign-in and storage. Nothing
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
                open(activity, projectId, null, true);
                return;
            }
        } else {
            ChatGptProject project = bookmarks.getLastProject();
            ChatGptConversation conversation = project == null ? null : project.getRememberedConversation();
            if (conversation != null && ChatGptUrl.parseConversation(conversation.url) != null) {
                open(activity, project.id, conversation.id, true);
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
        open(activity, projectId, conversationId, false);
    }

    private static void open(FragmentActivity activity, String projectId, String conversationId, boolean resume) {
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

        EmbeddedAssistant embedded = getEmbedded(activity);
        if (embedded != null && embedded.open(url, projectId, conversationId, resume)) return;
        openTab(activity, projectId, conversationId);
    }

    @Nullable
    static EmbeddedAssistant getEmbedded(@NonNull FragmentActivity activity) {
        if (!(activity instanceof EmbeddedAssistant.Host) || !EmbeddedAssistant.isEnabled(activity)) return null;
        return ((EmbeddedAssistant.Host) activity).getEmbeddedAssistant();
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
        else if (!start(activity, createBrowserIntent(url)))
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



    /** An intent that only browsers accept, unlike one for chatgpt.com, which the ChatGPT app may also accept. */
    @NonNull
    private static Intent createAnyBrowserIntent() {
        return new Intent(Intent.ACTION_VIEW, Uri.fromParts("http", "", null)).addCategory(Intent.CATEGORY_BROWSABLE);
    }

    @NonNull
    private static List<String> getBrowsers(@NonNull Context context) {
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PackageManager.MATCH_ALL : 0;
        List<String> packages = new ArrayList<>();
        for (ResolveInfo info : context.getPackageManager().queryIntentActivities(createAnyBrowserIntent(), flags))
            if (!packages.contains(info.activityInfo.packageName)) packages.add(info.activityInfo.packageName);
        return packages;
    }

    static boolean hasBrowser(@NonNull Context context) {
        return !getBrowsers(context).isEmpty();
    }

    /** Get the default browser if it supports Custom Tabs, or else another one that does, or else {@code null}. */
    @Nullable
    @VisibleForTesting
    static String findCustomTabsBrowser(@NonNull Context context) {
        return CustomTabsClient.getPackageName(context, getBrowsers(context));
    }

    @NonNull
    @VisibleForTesting
    static Intent createCustomTabIntent(@NonNull Context context, @NonNull String url, @NonNull String browser) {
        int background = ThemeManager.getSelectedThemeColor(context, R.attr.omatermColorBackground);
        CustomTabColorSchemeParams colors = new CustomTabColorSchemeParams.Builder()
            .setToolbarColor(background)
            .setSecondaryToolbarColor(background)
            .setNavigationBarColor(background)
            .setNavigationBarDividerColor(ThemeManager.getSelectedThemeColor(context, R.attr.omatermColorBorder))
            .build();

        // The package keeps the ChatGPT app from opening the link instead of the browser.
        CustomTabsIntent.Builder builder = new CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colors)
            .setShowTitle(true);
        if (EmbeddedAssistant.isPartialTabEnabled(context)) {
            int height = context.getResources().getDisplayMetrics().heightPixels;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && context instanceof FragmentActivity) {
                WindowMetrics metrics = ((FragmentActivity) context).getWindowManager().getCurrentWindowMetrics();
                Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                height = metrics.getBounds().height() - insets.top - insets.bottom;
            }
            if (height > 0)
                builder.setInitialActivityHeightPx(Math.max(1, Math.round(height * 0.8f)),
                    CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE);
        }
        return builder.build()
            .intent
            .setPackage(browser)
            .setData(Uri.parse(url));
    }

    /** Create an intent that opens {@code url} in the default browser, even if another app accepts such links. */
    @NonNull
    public static Intent createBrowserIntent(@NonNull String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
        // Android selects the app with this intent, and then sends it the one with the URL.
        intent.setSelector(createAnyBrowserIntent());
        // Without this, the browser would be opened in the task of the terminal.
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

}
