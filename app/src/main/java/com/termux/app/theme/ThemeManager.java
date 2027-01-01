package com.termux.app.theme;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.ContextThemeWrapper;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.terminal.TerminalPalette;
import com.termux.shared.theme.ThemeUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Stores the selected {@link OmaTermTheme}, and applies it to every activity of the app, including those of
 * termux-shared, which do not know the themes.
 *
 * A theme is applied while {@link Activity#onCreate(Bundle)} of the super class runs, which is before the views are
 * created. Activities that are not visible when the theme changes are recreated once they are started again.
 * Terminal sessions belong to the service, and are not affected by this.
 */
public final class ThemeManager implements Application.ActivityLifecycleCallbacks {

    @VisibleForTesting
    public static final String PREFERENCES_NAME = "omaterm_appearance";
    @VisibleForTesting
    public static final String KEY_THEME = "theme";

    @Nullable
    private static ThemeManager sInstance;

    private final Map<Activity, OmaTermTheme> mAppliedThemes = new WeakHashMap<>();
    private final Set<Activity> mStartedActivities = new HashSet<>();

    private ThemeManager() {}

    /** Should be called when the application is created, before any of its activities. */
    public static void init(@NonNull Application application) {
        sInstance = new ThemeManager();
        application.registerActivityLifecycleCallbacks(sInstance);
    }



    @NonNull
    private static SharedPreferences getPreferences(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public static OmaTermTheme getSelectedTheme(@NonNull Context context) {
        return OmaTermTheme.of(getPreferences(context).getString(KEY_THEME, null));
    }

    /**
     * Store {@code theme}, and apply it to all running terminal sessions and to the visible activities.
     * Must be called on the main thread.
     */
    public static void selectTheme(@NonNull Context context, @NonNull OmaTermTheme theme) {
        getPreferences(context).edit().putString(KEY_THEME, theme.getId()).apply();
        TerminalPalette.apply(context);

        if (sInstance != null) {
            for (Activity activity : new ArrayList<>(sInstance.mStartedActivities))
                sInstance.recreateIfOutdated(activity);
        }
    }



    /** Create a context for views that show {@code theme}, regardless of the selected one. */
    @NonNull
    public static Context createThemedContext(@NonNull Context context, @NonNull OmaTermTheme theme) {
        // Sets all attributes to those of the default theme first, in case that context has another one.
        Context themedContext = new ContextThemeWrapper(context, R.style.Theme_TermuxApp_DayNight_NoActionBar);
        applyOverlay(themedContext, theme);
        return themedContext;
    }

    /** Get a color of the selected theme for something that has no themed context, like a notification. */
    @ColorInt
    public static int getSelectedThemeColor(@NonNull Context context, @AttrRes int attr) {
        return ThemeUtils.getSystemAttrColor(createThemedContext(context, getSelectedTheme(context)), attr);
    }

    private static void applyOverlay(@NonNull Context context, @NonNull OmaTermTheme theme) {
        if (theme.getOverlay() != 0)
            context.getTheme().applyStyle(theme.getOverlay(), true);
    }

    /**
     * Apply the theme that {@code activity} already has again. AppCompat can reset it to the one of the manifest
     * if it handles a configuration change without recreating the activity.
     */
    public static void reapplyTheme(@NonNull Activity activity) {
        OmaTermTheme theme = sInstance == null ? null : sInstance.mAppliedThemes.get(activity);
        if (theme != null) applyOverlay(activity, theme);
    }

    private void recreateIfOutdated(@NonNull Activity activity) {
        OmaTermTheme theme = mAppliedThemes.get(activity);
        if (theme == null || theme == getSelectedTheme(activity) || activity.isFinishing()) return;

        if (activity instanceof TermuxActivity && !((TermuxActivity) activity).isWorkspaceReady()) return;

        activity.recreate();
    }

    /** Retry a deferred theme change once the terminal workspace can be recreated. */
    public static void onWorkspaceReady(@NonNull TermuxActivity activity) {
        if (sInstance != null && sInstance.mStartedActivities.contains(activity))
            sInstance.recreateIfOutdated(activity);
    }


    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
        OmaTermTheme theme = getSelectedTheme(activity);
        applyOverlay(activity, theme);
        mAppliedThemes.put(activity, theme);
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        mStartedActivities.add(activity);
        recreateIfOutdated(activity);
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {}

    @Override
    public void onActivityPaused(@NonNull Activity activity) {}

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        mStartedActivities.remove(activity);
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        mStartedActivities.remove(activity);
        mAppliedThemes.remove(activity);
    }

}
