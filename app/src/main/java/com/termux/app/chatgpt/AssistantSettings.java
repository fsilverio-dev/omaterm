package com.termux.app.chatgpt;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

public final class AssistantSettings {
    public static final String STORE = "omaterm_assistant_view";
    public static final String EMBEDDED = "embedded";
    public static final String PARTIAL_TAB = "partial_tab";
    public static final String DEFAULT = "default_provider";
    public static final String CONTINUE_SESSION = "continue_session";
    public static final String REMEMBER = "remember_provider";
    public static final String AUTOMATIC_POPUPS = "automatic_auth_popups";
    static final String RESET = "website_reset";
    private static final String SELECTED = "selected_provider";

    private AssistantSettings() {}

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    @Nullable
    static AssistantProvider preferred(Context context) {
        SharedPreferences preferences = preferences(context);
        AssistantProvider selected = preferences.getBoolean(REMEMBER, true) ?
            AssistantProvider.fromId(preferences.getString(SELECTED, null)) : null;
        return selected != null ? selected : AssistantProvider.fromId(preferences.getString(DEFAULT, null));
    }

    static void select(Context context, AssistantProvider provider) {
        SharedPreferences preferences = preferences(context);
        if (preferences.getBoolean(REMEMBER, true))
            preferences.edit().putString(SELECTED, provider.name()).apply();
    }

    static boolean continuesSession(Context context) {
        return preferences(context).getBoolean(CONTINUE_SESSION, true);
    }

    static String pageToOpen(Context context, AssistantProvider provider) {
        if (!continuesSession(context)) return provider.home;
        String page = provider.restorablePage(preferences(context).getString(pageKey(provider), null));
        return page != null ? page : provider.home;
    }

    static void rememberPage(Context context, AssistantProvider provider, String url) {
        String page = provider.restorablePage(url);
        if (page == null || !provider.isConversationOrProject(page) || !continuesSession(context)) return;
        SharedPreferences preferences = preferences(context);
        String key = pageKey(provider);
        if (!page.equals(preferences.getString(key, null)))
            preferences.edit().putString(key, page).apply();
    }

    static void resetSavedPages(Context context) {
        SharedPreferences preferences = preferences(context);
        SharedPreferences.Editor editor = preferences.edit();
        for (AssistantProvider provider : AssistantProvider.values()) editor.remove(pageKey(provider));
        editor.putLong(RESET, preferences.getLong(RESET, 0) + 1).apply();
    }

    private static String pageKey(AssistantProvider provider) {
        return "last_page_" + provider.name();
    }

    public static void forgetSelection(Context context) {
        preferences(context).edit().remove(SELECTED).apply();
    }
}
