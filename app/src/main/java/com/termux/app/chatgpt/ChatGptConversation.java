package com.termux.app.chatgpt;

import androidx.annotation.NonNull;

/** A named link to a conversation. Its content is never read or stored. */
public final class ChatGptConversation {

    @NonNull public final String id;
    @NonNull public final String name;
    @NonNull public final String url;

    ChatGptConversation(@NonNull String id, @NonNull String name, @NonNull String url) {
        this.id = id;
        this.name = name;
        this.url = url;
    }

}
