package com.termux.app.chatgpt;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates the private ChatGPT links that can be saved and opened. The whole text must match, and the result is built
 * from the constant origin and the matched path, so that nothing depends on how a browser parses unusual URLs.
 *
 * Public share links and all other pages are rejected. The query and fragment are dropped, since they are not needed
 * to find a conversation, and a query can also contain a prompt.
 */
public final class ChatGptUrl {

    private static final String ORIGIN = "https://chatgpt.com";

    /** The start page. It cannot be saved as a bookmark. */
    static final String HOME = ORIGIN + "/";

    private static final String CONVERSATION = "/c/[A-Za-z0-9_-]{8,128}";
    /** A GPT, or a project if it starts with {@code g-p-}. The id is followed by an optional readable name. */
    private static final String GPT = "/g/g-[A-Za-z0-9][A-Za-z0-9._~-]{0,255}";
    private static final String PROJECT = "/g/g-p-[A-Za-z0-9][A-Za-z0-9._~-]{0,255}";

    private static final Pattern CONVERSATION_URL = createPattern("(?:" + GPT + ")?" + CONVERSATION);
    private static final Pattern PROJECT_URL = createPattern(PROJECT + "(?:/project)?");

    private ChatGptUrl() {}

    @NonNull
    private static Pattern createPattern(@NonNull String path) {
        // Only the scheme and host are not case-sensitive.
        return Pattern.compile("(?i:https://chatgpt\\.com)(" + path + ")/?(?:[?#][!-~]*)?");
    }

    /** Get the normalized URL of a conversation, or {@code null} if {@code url} is not one. */
    @Nullable
    public static String parseConversation(@Nullable String url) {
        return parse(CONVERSATION_URL, url);
    }

    /** Get the normalized URL of a project, or {@code null} if {@code url} is not one. */
    @Nullable
    public static String parseProject(@Nullable String url) {
        return parse(PROJECT_URL, url);
    }

    @Nullable
    private static String parse(@NonNull Pattern pattern, @Nullable String url) {
        if (url == null) return null;
        Matcher matcher = pattern.matcher(url.trim());
        return matcher.matches() ? ORIGIN + matcher.group(1) : null;
    }

}
