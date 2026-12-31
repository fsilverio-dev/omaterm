package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.update.UpdateException.Reason;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

/** Sends cancellable requests for the updater, and converts their errors to an {@link UpdateException}. */
final class HttpRequests {

    /** The running operation, which can be cancelled from another thread. */
    interface Operation {
        /** Throws a {@link java.util.concurrent.CancellationException} if it was cancelled. */
        void throwIfCancelled();
    }

    private final HttpClient mClient;
    private final boolean mFollowRedirects;

    /** Without {@code followRedirects}, a redirect is an error like any other unexpected status. */
    HttpRequests(@NonNull HttpClient client, boolean followRedirects) {
        mClient = client;
        mFollowRedirects = followRedirects;
    }

    /** Get a small text file. {@code missing} is the reason of the error if it does not exist. */
    @NonNull
    String getText(@NonNull String url, @NonNull String accept, int maxBytes, @NonNull Reason missing,
                   @NonNull Operation operation) throws UpdateException {
        try (HttpClient.Response response = open(url, accept, missing, operation)) {
            InputStream input = getBody(response);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = read(input, buffer, operation)) != -1) {
                if (output.size() + count > maxBytes)
                    throw new UpdateException(Reason.INVALID_RESPONSE, "Response too large: " + url);
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @NonNull
    HttpClient.Response open(@NonNull String url, @NonNull String accept, @NonNull Reason missing,
                             @NonNull Operation operation) throws UpdateException {
        operation.throwIfCancelled();
        HttpClient.Response response;
        try {
            response = mClient.get(url, accept, mFollowRedirects);
        } catch (IOException e) {
            throw fromNetworkError(e);
        }
        if (response.getStatus() == 200) return response;

        try {
            throw fromStatus(response, url, missing);
        } finally {
            response.close();
        }
    }

    @NonNull
    static InputStream getBody(@NonNull HttpClient.Response response) throws UpdateException {
        try {
            return response.getBody();
        } catch (IOException e) {
            throw fromNetworkError(e);
        }
    }

    static int read(@NonNull InputStream input, @NonNull byte[] buffer, @NonNull Operation operation) throws UpdateException {
        operation.throwIfCancelled();
        int count;
        try {
            count = input.read(buffer);
        } catch (IOException e) {
            // Also reports the cancellation instead of an error if both happened.
            operation.throwIfCancelled();
            throw fromNetworkError(e);
        }
        operation.throwIfCancelled();
        return count;
    }

    @NonNull
    private static UpdateException fromNetworkError(@NonNull IOException e) {
        Reason reason = Reason.NETWORK;
        if (e instanceof SocketTimeoutException) reason = Reason.TIMEOUT;
        else if (e instanceof UnknownHostException || e instanceof ConnectException || e instanceof NoRouteToHostException)
            reason = Reason.OFFLINE;
        return new UpdateException(reason, "Request failed: " + e, e);
    }

    @NonNull
    private static UpdateException fromStatus(@NonNull HttpClient.Response response, @NonNull String url, @NonNull Reason missing) {
        int status = response.getStatus();
        String message = "HTTP status " + status + " for " + url;
        long retryAfterSeconds = parseLong(response.getHeader("Retry-After"));
        boolean isLimitUsed = "0".equals(response.getHeader("X-RateLimit-Remaining"));

        if (status == 429 || (status == 403 && (isLimitUsed || retryAfterSeconds > 0))) {
            long retryAt = 0;
            if (retryAfterSeconds > 0) retryAt = System.currentTimeMillis() + retryAfterSeconds * 1000;
            else if (isLimitUsed) retryAt = parseLong(response.getHeader("X-RateLimit-Reset")) * 1000;
            return new UpdateException(Reason.RATE_LIMITED, message, null, retryAt);
        }
        return new UpdateException(status == 404 ? missing : Reason.SERVER, message);
    }

    private static long parseLong(@Nullable String value) {
        // Limited to a length that cannot overflow in milliseconds.
        return value != null && value.matches("[0-9]{1,12}") ? Long.parseLong(value) : 0;
    }

}
