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
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Creates $PREFIX/etc/profile.d/omaterm.sh, which shows a compact header after "clear" in Bash. The upstream
 * $PREFIX/etc/profile reads that directory before ~/.bashrc. No package owns the file. Check docs/welcome-message.md.
 */
final class OmaTermShellIntegration {

    private static final String LOG_TAG = "OmaTermShellIntegration";

    /** The content last provided by the app, used to detect files changed or deleted by the user. */
    @VisibleForTesting
    static final String KEY_CLEAR_SCRIPT = "clear_script";

    private OmaTermShellIntegration() {}

    /**
     * Create the file, or update it if it was not changed since OmaTerm created it. Never throws.
     *
     * @param isNewPrefix Whether $PREFIX was just installed, so that a missing file was not deleted by the user.
     */
    static void initialize(@NonNull Context context, boolean isNewPrefix) {
        initialize(context, new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/profile.d/omaterm.sh"), isNewPrefix);
    }

    @VisibleForTesting
    static void initialize(@NonNull Context context, @NonNull File file, boolean isNewPrefix) {
        try {
            SharedPreferences preferences = context.getSharedPreferences(OmaTermMotd.PREFERENCES_NAME, Context.MODE_PRIVATE);
            String previous = isNewPrefix ? null : preferences.getString(KEY_CLEAR_SCRIPT, null);
            String script = getScript(context);
            if (script.equals(previous)) return;

            // Without this directory, nothing would read the file.
            if (!file.getParentFile().isDirectory()) return;

            if (previous == null) {
                // Returns false for anything that already exists, including dangling symlinks.
                if (file.createNewFile()) replace(file, script);
            } else if (file.isFile() && previous.equals(read(file))) {
                replace(file, script);
            }

            // Not set on failure, so that it is tried again on the next start.
            preferences.edit().putString(KEY_CLEAR_SCRIPT, script).commit();
        } catch (Exception e) {
            // The header is optional, and must not prevent login.
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to create \"" + file + "\"", e);
        }
    }

    private static String read(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            return new String(ByteStreams.toByteArray(in), StandardCharsets.UTF_8);
        }
    }

    /** Replace the file atomically, since a shell may be starting. */
    private static void replace(File file, String content) throws IOException {
        // Does not end with ".sh", so that shells do not read it.
        File temp = new File(file.getPath() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
            }
            if (!temp.renameTo(file))
                throw new IOException("Failed to rename \"" + temp + "\"");
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
            // Do not leave the empty file from createNewFile(), since it would be preserved on the next start.
            if (file.length() == 0) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
            throw e;
        }
    }

    @VisibleForTesting
    static String getScript(@NonNull Context context) throws IOException {
        return new String(OmaTermMotd.getScript(context, R.raw.omaterm_clear), StandardCharsets.UTF_8);
    }

}
