package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * A normalized HTTPS URL of the private server. It never has credentials, a query or a fragment, and its path only
 * has characters that do not need escaping, so that there is only one way to read it.
 */
final class HttpsUrl {

    private static final int MAX_LENGTH = 2000;

    /** The scheme, host, and port if it is not the default. */
    @NonNull private final String mOrigin;
    @NonNull private final String mPath;

    private HttpsUrl(@NonNull String origin, @NonNull String path) {
        mOrigin = origin;
        mPath = path;
    }

    /** Returns {@code null} if {@code text} is not such a URL. */
    @Nullable
    static HttpsUrl parse(@NonNull String text) {
        if (text.length() > MAX_LENGTH) return null;
        URI uri;
        try {
            uri = new URI(text);
        } catch (URISyntaxException e) {
            return null;
        }

        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || host.isEmpty()) return null;
        if (uri.getRawAuthority().contains("@") || uri.getRawQuery() != null || uri.getRawFragment() != null) return null;
        int port = uri.getPort();
        if (port == 0 || port > 65535) return null;

        String path = uri.getRawPath();
        if (path == null || path.isEmpty()) path = "/";
        if (!path.matches("(/[0-9A-Za-z._~-]+)*/?")) return null;
        for (String segment : path.split("/"))
            if (segment.equals(".") || segment.equals("..")) return null;

        String origin = "https://" + host.toLowerCase(Locale.ROOT) + (port == -1 || port == 443 ? "" : ":" + port);
        return new HttpsUrl(origin, path);
    }

    /** Get the same URL as a directory, so that references are resolved below it. */
    @NonNull
    HttpsUrl asDirectory() {
        return mPath.endsWith("/") ? this : new HttpsUrl(mOrigin, mPath + "/");
    }

    /** Resolve a relative or absolute {@code reference}, or return {@code null} if it is invalid or has another origin. */
    @Nullable
    HttpsUrl resolve(@NonNull String reference) {
        HttpsUrl url;
        try {
            url = parse(new URI(toString()).resolve(new URI(reference)).toString());
        } catch (URISyntaxException e) {
            return null;
        }
        return url != null && url.mOrigin.equals(mOrigin) ? url : null;
    }

    @NonNull
    @Override
    public String toString() {
        return mOrigin + mPath;
    }

}
