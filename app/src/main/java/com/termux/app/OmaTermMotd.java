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
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Creates the default ~/.termux/motd.sh, which the upstream login script runs instead of showing
 * $PREFIX/etc/motd, and updates it as long as the user has not changed it. Check docs/welcome-message.md.
 */
final class OmaTermMotd {

    private static final String LOG_TAG = "OmaTermMotd";

    @VisibleForTesting
    static final String PREFERENCES_NAME = "omaterm";
    @VisibleForTesting
    static final String KEY_MOTD_INITIALIZED = "motd_initialized";

    private static final String VERSION_PLACEHOLDER = "@OMATERM_VERSION@";
    /** The versions that app/build.gradle accepts. Must not match anything that a user could have added. */
    private static final Pattern VERSION_PATTERN = Pattern.compile("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?");

    /**
     * All scripts that earlier versions of OmaTerm have created, which showed the version. The current one does not, since
     * the workspace header does. If it is changed, then a copy of it must be added here, and never be changed.
     */
    @RawRes
    private static final int[] STOCK_SCRIPTS = {R.raw.omaterm_motd_v3, R.raw.omaterm_motd_v2, R.raw.omaterm_motd_v1};
    /** Larger than all of these, so that other files are not read. */
    private static final int MAX_STOCK_LENGTH = 8 * 1024;

    private OmaTermMotd() {}

    /**
     * Create the file once per installation, unless something already exists at its path, and otherwise update it if it
     * is exactly one that a previous version of OmaTerm created. Never throws.
     */
    static void initialize(@NonNull Context context) {
        initialize(context, new File(TermuxConstants.TERMUX_DATA_HOME_DIR, "motd.sh"));
    }

    @VisibleForTesting
    static void initialize(@NonNull Context context, @NonNull File file) {
        try {
            SharedPreferences preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
            byte[] script = getScript(context);
            if (!preferences.getBoolean(KEY_MOTD_INITIALIZED, false)) {
                createIfAbsent(file, script);

                // Also set if a file already existed, so that a file deleted by the user is not recreated.
                // Not set on failure, so that it is tried again on the next start.
                preferences.edit().putBoolean(KEY_MOTD_INITIALIZED, true).commit();
            }
            updateIfStock(context, file, script);
        } catch (Exception e) {
            // The welcome message is optional, and must not prevent login.
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to create or update \"" + file + "\"", e);
        }
    }

    /** The content decides, since the versions that created the file did not store that they did. */
    private static void updateIfStock(Context context, File file, byte[] script) throws IOException {
        if (!file.isFile() || file.length() > MAX_STOCK_LENGTH || isSymlink(file)) return;

        byte[] content;
        try (InputStream in = new FileInputStream(file)) {
            content = ByteStreams.toByteArray(in);
        }
        if (Arrays.equals(content, script) || !isStock(context, content)) return;

        // Replaced atomically, since a shell may be starting. The temporary file has a unique name, since this directory
        // belongs to the user.
        File temp = File.createTempFile("motd", ".tmp", file.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(script);
            }
            if (!temp.setExecutable(true, true) || !temp.renameTo(file))
                throw new IOException("Failed to replace file");
        } finally {
            // Does nothing after it was renamed.
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
        }
    }

    /** Whether {@code content} is exactly one of {@link #STOCK_SCRIPTS}, with any version. */
    private static boolean isStock(Context context, byte[] content) throws IOException {
        for (int resource : STOCK_SCRIPTS)
            if (matchesTemplate(context, resource, content)) return true;
        return false;
    }

    /** Whether {@code content} is the script of {@code resource}, which has a version, with any version. */
    static boolean matchesTemplate(@NonNull Context context, @RawRes int resource, @NonNull byte[] content) throws IOException {
        String text = new String(content, StandardCharsets.UTF_8);
        String template = getTemplate(context, resource);
        int index = template.indexOf(VERSION_PLACEHOLDER);
        String start = template.substring(0, index);
        String end = template.substring(index + VERSION_PLACEHOLDER.length());
        return text.length() > start.length() + end.length() && text.startsWith(start) && text.endsWith(end) &&
            VERSION_PATTERN.matcher(text.substring(start.length(), text.length() - end.length())).matches();
    }

    /** Only checks the file itself, since the directory can be a symlink too. java.nio.file needs Android 8. */
    static boolean isSymlink(File file) throws IOException {
        File inRealDirectory = new File(file.getParentFile().getCanonicalFile(), file.getName());
        return !inRealDirectory.getCanonicalFile().equals(inRealDirectory.getAbsoluteFile());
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
        return getTemplate(context, resource)
            .replace(VERSION_PLACEHOLDER, BuildConfig.OMATERM_VERSION_NAME)
            .getBytes(StandardCharsets.UTF_8);
    }

    /** Get a script from the resources, with all placeholders replaced except the version. */
    private static String getTemplate(@NonNull Context context, @RawRes int resource) throws IOException {
        try (InputStream in = context.getResources().openRawResource(resource)) {
            return new String(ByteStreams.toByteArray(in), StandardCharsets.UTF_8)
                .replace("@TERMUX_PREFIX@", TermuxConstants.TERMUX_PREFIX_DIR_PATH);
        }
    }

}
