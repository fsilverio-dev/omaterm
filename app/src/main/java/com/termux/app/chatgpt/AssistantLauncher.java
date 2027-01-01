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

import java.util.ArrayList;
import java.util.List;

public final class AssistantLauncher {
    public static final int REQUEST_PARTIAL_TAB = 8017;
    private static final LaunchGuard GUARD = new LaunchGuard();

    private AssistantLauncher() {}

    public static void openPreferred(FragmentActivity activity) {
        EmbeddedAssistant embedded = getEmbedded(activity);
        if (embedded != null && embedded.showLoaded()) return;
        AssistantProvider provider = AssistantSettings.preferred(activity);
        if (provider == null) AssistantPicker.show(activity);
        else open(activity, provider);
    }

    static void open(FragmentActivity activity, AssistantProvider provider) {
        AssistantSettings.select(activity, provider);
        EmbeddedAssistant embedded = getEmbedded(activity);
        if (embedded != null && embedded.open(provider)) return;
        openTab(activity, provider);
    }

    static void openBrowser(FragmentActivity activity, AssistantProvider provider) {
        try {
            activity.startActivity(createBrowserIntent(provider.home));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(activity, R.string.error_chatgpt_no_browser, Toast.LENGTH_LONG).show();
        }
    }

    @Nullable
    static EmbeddedAssistant getEmbedded(@NonNull FragmentActivity activity) {
        if (!(activity instanceof EmbeddedAssistant.Host) || !EmbeddedAssistant.isEnabled(activity)) return null;
        return ((EmbeddedAssistant.Host) activity).getEmbeddedAssistant();
    }

    /** The active Assistant always hands off to the provider home. */
    static void openTab(FragmentActivity activity, AssistantProvider provider) {
        if (GUARD.isActive()) return;
        String url = provider.home;
        String browser = findCustomTabsBrowser(activity);
        if (browser != null) {
            Intent intent = createCustomTabIntent(activity, url, browser);
            GUARD.start(activity);
            try {
                // Chrome accepts a result launch for Partial Custom Tabs without a service session.
                // The activity result does not represent authentication.
                if (intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX))
                    activity.startActivityForResult(intent, REQUEST_PARTIAL_TAB);
                else
                    activity.startActivity(intent);
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
                GUARD.release();
            }
        }
        openBrowser(activity, provider);
    }

    /** An intent that only browsers accept, unlike provider links that Android may resolve to native apps. */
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

        // Pin the Custom Tab to a browser even when a provider app handles the link.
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
