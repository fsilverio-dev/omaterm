package com.termux.app;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.RawRes;
import androidx.annotation.VisibleForTesting;

import com.google.common.io.ByteStreams;
import com.termux.BuildConfig;
import com.termux.R;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Creates the default ~/.termux/motd.sh, which the upstream login script runs instead of showing
 * $PREFIX/etc/motd. Check docs/welcome-message.md.
 */
final class OmaTermMotd {

    private static final String LOG_TAG = "OmaTermMotd";

    @VisibleForTesting
    static final String PREFERENCES_NAME = "omaterm";
    @VisibleForTesting
    static final String KEY_MOTD_INITIALIZED = "motd_initialized";

    private OmaTermMotd() {}

    /** Create the file once per installation, unless something already exists at its path. Never throws. */
    static void initialize(@NonNull Context context) {
        initialize(context, new File(TermuxConstants.TERMUX_DATA_HOME_DIR, "motd.sh"));
    }

    @VisibleForTesting
    static void initialize(@NonNull Context context, @NonNull File file) {
        try {
            SharedPreferences preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
            if (preferences.getBoolean(KEY_MOTD_INITIALIZED, false)) return;

            createIfAbsent(file, getScript(context));

            // Also set if a file already existed, so that a file deleted by the user is not recreated.
            // Not set on failure, so that it is tried again on the next start.
            preferences.edit().putBoolean(KEY_MOTD_INITIALIZED, true).commit();
        } catch (Exception e) {
            // The welcome message is optional, and must not prevent login.
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to create \"" + file + "\"", e);
        }
    }

    private static void createIfAbsent(File file, byte[] content) throws IOException {
        // If this fails, then so does createNewFile().
        //noinspection ResultOfMethodCallIgnored
        file.getParentFile().mkdirs();

        // This uses O_CREAT | O_EXCL, so it returns false for any existing file, directory or symlink,
        // including dangling symlinks, which File.exists() would report as absent.
        if (!file.createNewFile()) return;

        try {
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(content);
            }
            if (!file.setExecutable(true, true))
                throw new IOException("Failed to make file executable");
        } catch (IOException | RuntimeException e) {
            // Do not leave a partial script, since it would be preserved on the next start.
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            throw e;
        }
    }

    @VisibleForTesting
    static byte[] getScript(@NonNull Context context) throws IOException {
        return getScript(context, R.raw.omaterm_motd);
    }

    /** Get a script from the resources, with its placeholders replaced. */
    static byte[] getScript(@NonNull Context context, @RawRes int resource) throws IOException {
        try (InputStream in = context.getResources().openRawResource(resource)) {
            return new String(ByteStreams.toByteArray(in), StandardCharsets.UTF_8)
                .replace("@TERMUX_PREFIX@", TermuxConstants.TERMUX_PREFIX_DIR_PATH)
                .replace("@OMATERM_VERSION@", BuildConfig.OMATERM_VERSION_NAME)
                .getBytes(StandardCharsets.UTF_8);
        }
    }

}
