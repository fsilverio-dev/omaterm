package com.termux.app.chatgpt;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A local bookmark for a project, with its conversations. Changed with {@link ChatGptBookmarks}. */
public final class ChatGptProject {

    /** What {@link #location} is. The values are stored. */
    public enum LocationType {
        NONE("none"),
        /** A folder on this device. */
        LOCAL("local"),
        /** A text entered by the user, like {@code host:path}. It is only shown, and never used to connect. */
        REMOTE("remote");

        private final String mValue;

        LocationType(String value) {
            mValue = value;
        }

        @NonNull
        String getValue() {
            return mValue;
        }

        @NonNull
        static LocationType of(@Nullable String value) {
            for (LocationType type : values())
                if (type.mValue.equals(value)) return type;
            return NONE;
        }
    }

    /** Does not change when the project is edited. */
    @NonNull public final String id;
    @NonNull public final String name;
    @NonNull public final LocationType locationType;
    /** Empty for {@link LocationType#NONE}. */
    @NonNull public final String location;
    /** The page of the project, or {@code null} if it is not set. */
    @Nullable public final String url;
    @NonNull public final List<ChatGptConversation> conversations;
    @Nullable final String rememberedId;

    ChatGptProject(@NonNull String id, @NonNull String name, @NonNull LocationType locationType, @NonNull String location,
                   @Nullable String url, @NonNull List<ChatGptConversation> conversations, @Nullable String rememberedId) {
        this.id = id;
        this.name = name;
        this.locationType = locationType;
        this.location = location;
        this.url = url;
        this.conversations = Collections.unmodifiableList(new ArrayList<>(conversations));
        this.rememberedId = rememberedId;
    }

    @Nullable
    public ChatGptConversation getConversation(@Nullable String conversationId) {
        for (ChatGptConversation conversation : conversations)
            if (conversation.id.equals(conversationId)) return conversation;
        return null;
    }

    /** Get the conversation that was last opened, or {@code null} if there is none or it has been removed. */
    @Nullable
    public ChatGptConversation getRememberedConversation() {
        return getConversation(rememberedId);
    }

}
