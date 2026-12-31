package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;

/** The network access of the updater, so that tests do not need any. */
public interface HttpClient {

    /**
     * Send a GET request. Responses with an error status are returned, and not thrown. So are redirects without
     * {@code followRedirects}, which can otherwise lead to another host.
     */
    @NonNull
    Response get(@NonNull String url, @NonNull String accept, boolean followRedirects) throws IOException;

    interface Response extends Closeable {

        int getStatus();

        @Nullable
        String getHeader(@NonNull String name);

        /** Only valid for a successful response. */
        @NonNull
        InputStream getBody() throws IOException;

        @Override
        void close();

    }

}
