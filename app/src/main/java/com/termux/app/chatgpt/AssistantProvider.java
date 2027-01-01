package com.termux.app.chatgpt;

import android.net.Uri;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import com.termux.R;

/** Provider destinations and the top-level origins needed by their embedded sign-in flows. */
public enum AssistantProvider {
    CHATGPT("ChatGPT", "chatgpt.com", R.drawable.ic_shortcut_chatgpt),
    CLAUDE("Claude", "claude.ai", R.drawable.ic_assistant_claude),
    GEMINI("Google Gemini", "gemini.google.com", R.drawable.ic_assistant_gemini);

    public final String title;
    public final String home;
    @DrawableRes public final int icon;
    private final String host;

    AssistantProvider(String title, String host, @DrawableRes int icon) {
        this.title = title;
        this.host = host;
        this.icon = icon;
        home = "https://" + host + "/";
    }

    @Nullable
    public static AssistantProvider fromId(@Nullable String id) {
        for (AssistantProvider provider : values())
            if (provider.name().equals(id)) return provider;
        return null;
    }

    boolean allows(Uri uri, boolean signingIn) {
        if (!isHttps(uri)) return false;
        if (isSite(uri) || isFirstPartyAuth(uri)) return true;
        if (isHost(uri, "accounts.google.com")) return true;
        return signingIn && (isHost(uri, "accounts.youtube.com") || isHost(uri, "myaccount.google.com") ||
            isHost(uri, "www.google.com") || isHost(uri, "oauthaccount.googleusercontent.com"));
    }

    boolean isSite(Uri uri) {
        return isHttps(uri) && isHost(uri, host);
    }

    boolean isAuth(Uri uri) {
        return isFirstPartyAuth(uri) || isHost(uri, "accounts.google.com") ||
            isHost(uri, "accounts.youtube.com") || isHost(uri, "oauthaccount.googleusercontent.com");
    }

    private boolean isFirstPartyAuth(Uri uri) {
        if (this == CHATGPT && (isHost(uri, "auth.openai.com") || isHost(uri, "auth0.openai.com"))) return true;
        String path = uri.getPath();
        if (!isSite(uri) || path == null) return false;
        return path.equals("/auth") || path.startsWith("/auth/") || path.startsWith("/api/auth/") ||
            path.equals("/login") || path.startsWith("/login/") || path.equals("/oauth") ||
            path.startsWith("/oauth/") || path.equals("/oauth2") || path.startsWith("/oauth2/");
    }

    static boolean isHttps(Uri uri) {
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null &&
            (uri.getPort() == -1 || uri.getPort() == 443);
    }

    private static boolean isHost(Uri uri, String host) {
        return host.equalsIgnoreCase(uri.getHost());
    }

    private static boolean hasAuthResponse(Uri uri) {
        // A first-party callback can use a normal page path with an OAuth response in its query or fragment.
        if (uri.getQueryParameter("code") != null || uri.getQueryParameter("error") != null ||
            uri.getQueryParameter("id_token") != null || uri.getQueryParameter("access_token") != null) return true;
        String fragment = uri.getFragment();
        if (fragment == null) return false;
        for (String parameter : fragment.split("&"))
            if (parameter.startsWith("code=") || parameter.startsWith("error=") ||
                parameter.startsWith("id_token=") || parameter.startsWith("access_token=")) return true;
        return false;
    }

    /** The provider's landing page must not replace the most recent conversation or project. */
    boolean isConversationOrProject(String safePage) {
        return !home.equals(safePage) &&
            (this != GEMINI || !(safePage.equals(home + "app") || safePage.equals(home + "app/")));
    }

    @Nullable
    String restorablePage(@Nullable String url) {
        if (url == null) return null;
        Uri uri = Uri.parse(url);
        if (!isSite(uri) || isAuth(uri) || hasAuthResponse(uri)) return null;
        if (home.equals(url)) return home;
        String path = uri.getEncodedPath();
        if (path == null || path.isEmpty() || "/".equals(path)) return home;
        switch (this) {
            case CHATGPT:
                String clean = home + path.substring(1);
                String conversation = ChatGptUrl.parseConversation(clean);
                return conversation != null ? conversation : ChatGptUrl.parseProject(clean);
            case CLAUDE:
                return path.matches("/chat/[A-Za-z0-9-]+/?") || path.matches("/project/[A-Za-z0-9_-]{1,128}/?") ?
                    home + path.substring(1) : null;
            case GEMINI:
                return path.matches("/app(/[A-Za-z0-9-]+)?/?") ? home + path.substring(1) : null;
            default:
                return null;
        }
    }
}
