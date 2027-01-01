package com.termux.app;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.google.common.io.ByteStreams;
import com.termux.R;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Removes $PREFIX/etc/profile.d/omaterm.sh, which earlier versions created to show a header after "clear" in Bash. The
 * workspace header replaces it. A file that the user changed is kept. Check docs/welcome-message.md.
 */
final class OmaTermShellIntegration {

    private static final String LOG_TAG = "OmaTermShellIntegration";

    /** The content that an earlier version stored when it created or updated the file. */
    @VisibleForTesting
    static final String KEY_CLEAR_SCRIPT = "clear_script";

    /** Larger than the stock script, so that other files are not read. */
    private static final int MAX_STOCK_LENGTH = 8 * 1024;

    private OmaTermShellIntegration() {}

    /** Remove the file if it is a stock one. Never throws. */
    static void initialize(@NonNull Context context) {
        initialize(context, new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/profile.d/omaterm.sh"));
    }

    @VisibleForTesting
    static void initialize(@NonNull Context context, @NonNull File file) {
        try {
            SharedPreferences preferences = context.getSharedPreferences(OmaTermMotd.PREFERENCES_NAME, Context.MODE_PRIVATE);
            if (file.isFile() && file.length() <= MAX_STOCK_LENGTH && !OmaTermMotd.isSymlink(file)) {
                byte[] content;
                try (InputStream in = new FileInputStream(file)) {
                    content = ByteStreams.toByteArray(in);
                }
                // The content decides too, since the stored one may not be that of the file.
                boolean isStock = new String(content, StandardCharsets.UTF_8)
                    .equals(preferences.getString(KEY_CLEAR_SCRIPT, null)) ||
                    OmaTermMotd.matchesTemplate(context, R.raw.omaterm_clear, content);
                // Kept on failure, so that it is tried again on the next start.
                if (isStock && !file.delete()) throw new IOException("Failed to delete file");
            }
            preferences.edit().remove(KEY_CLEAR_SCRIPT).apply();
        } catch (Exception e) {
            // Must not prevent login.
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to remove \"" + file + "\"", e);
        }
    }

}
