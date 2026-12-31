package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import javax.net.ssl.HttpsURLConnection;

/** Sends requests over HTTPS with the platform classes. It sends no credentials, and nothing about the device or user. */
public final class UrlConnectionHttpClient implements HttpClient {

    private static final int CONNECT_TIMEOUT_MILLIS = 15000;
    /** Also limits how long a cancelled request can block the next one. */
    private static final int READ_TIMEOUT_MILLIS = 15000;

    @NonNull
    @Override
    public Response get(@NonNull String url, @NonNull String accept, boolean followRedirects) throws IOException {
        // Throws for any other protocol. Redirects are never followed to another protocol.
        URL parsedUrl = new URL(url);
        if (!"https".equals(parsedUrl.getProtocol())) throw new IOException("Not an HTTPS URL: " + url);

        HttpsURLConnection connection = (HttpsURLConnection) parsedUrl.openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
            connection.setReadTimeout(READ_TIMEOUT_MILLIS);
            connection.setInstanceFollowRedirects(followRedirects);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", accept);
            // Otherwise the platform adds gzip, and hides the length of the content.
            connection.setRequestProperty("Accept-Encoding", "identity");
            // GitHub requires one, and the default contains the device model.
            connection.setRequestProperty("User-Agent", "app-updater");
            return new ConnectionResponse(connection, connection.getResponseCode());
        } catch (IOException | RuntimeException e) {
            connection.disconnect();
            throw e;
        }
    }

    private static final class ConnectionResponse implements Response {

        private final HttpURLConnection mConnection;
        private final int mStatus;

        ConnectionResponse(@NonNull HttpURLConnection connection, int status) {
            mConnection = connection;
            mStatus = status;
        }

        @Override
        public int getStatus() {
            return mStatus;
        }

        @Nullable
        @Override
        public String getHeader(@NonNull String name) {
            return mConnection.getHeaderField(name);
        }

        @NonNull
        @Override
        public InputStream getBody() throws IOException {
            return mConnection.getInputStream();
        }

        @Override
        public void close() {
            mConnection.disconnect();
        }

    }

}
