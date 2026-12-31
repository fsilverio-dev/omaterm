package com.termux.app.update;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

/** Stores where the updater looks for releases. There is no default server, and no fallback to another source. */
public final class UpdateSettings {

    /** The values are stored, and also used by the settings screen. */
    public enum Source {
        PRIVATE("private"),
        GITHUB("github");

        private final String mValue;

        Source(String value) {
            mValue = value;
        }

        @NonNull
        public String getValue() {
            return mValue;
        }

        /** Get the source for {@code value}, or {@link #PRIVATE} if it is not known. */
        @NonNull
        public static Source of(@Nullable String value) {
            for (Source source : values())
                if (source.mValue.equals(value)) return source;
            return PRIVATE;
        }
    }

    @VisibleForTesting
    static final String PREFERENCES_NAME = "omaterm_updates";
    @VisibleForTesting
    static final String KEY_SOURCE = "source";
    @VisibleForTesting
    static final String KEY_PRIVATE_URL = "private_url";

    private final SharedPreferences mPreferences;

    public UpdateSettings(@NonNull Context context) {
        mPreferences = context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public Source getSource() {
        return Source.of(mPreferences.getString(KEY_SOURCE, null));
    }

    public void setSource(@NonNull Source source) {
        mPreferences.edit().putString(KEY_SOURCE, source.getValue()).apply();
    }

    @Nullable
    HttpsUrl getPrivateServer() {
        String url = mPreferences.getString(KEY_PRIVATE_URL, null);
        return url == null ? null : HttpsUrl.parse(url);
    }

    /** Get the normalized base URL of the private server, or {@code null} if it is not set. */
    @Nullable
    public String getPrivateUrl() {
        HttpsUrl server = getPrivateServer();
        return server == null ? null : server.toString();
    }

    /**
     * Set the base URL of the private server. An empty one removes the setting.
     *
     * @return Returns {@code false} if {@code url} is not valid, in which case the setting is not changed.
     */
    public boolean setPrivateUrl(@NonNull String url) {
        url = url.trim();
        HttpsUrl server = url.isEmpty() ? null : HttpsUrl.parse(url);
        if (server == null && !url.isEmpty()) return false;
        // A null value removes the key.
        mPreferences.edit().putString(KEY_PRIVATE_URL, server == null ? null : server.asDirectory().toString()).apply();
        return true;
    }

    /** Whether the selected source can be used. */
    public boolean isConfigured() {
        return getSource() == Source.GITHUB || getPrivateServer() != null;
    }

}
