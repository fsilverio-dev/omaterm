package com.termux.app.terminal;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalColorScheme;
import com.termux.terminal.TerminalColors;
import com.termux.terminal.TerminalEmulator;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/** The terminal colors of the selected theme, overridden by those of the user's {@code colors.properties}. */
public final class TerminalPalette {

    private static final String LOG_TAG = "TerminalPalette";

    private TerminalPalette() {}

    /** Whether the user has a {@code colors.properties} file, which is only read and never changed. */
    public static boolean hasUserColors() {
        return TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE.isFile();
    }

    /** Update the default colors of the terminal, and all running sessions if these have changed. */
    public static void apply(@NonNull Context context) {
        TermuxShellManager shellManager = TermuxShellManager.getShellManager();
        apply(context, ThemeManager.getSelectedTheme(context), TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE,
            shellManager == null ? Collections.emptyList() : shellManager.mTermuxSessions);
    }

    @VisibleForTesting
    static void apply(@NonNull Context context, @NonNull OmaTermTheme theme, @NonNull File colorsFile,
                      @NonNull List<TermuxSession> sessions) {
        int[] oldColors = TerminalColors.COLOR_SCHEME.mDefaultColors.clone();
        try {
            TerminalColors.COLOR_SCHEME.updateWith(loadProperties(context, theme, colorsFile));
        } catch (IOException | RuntimeException e) {
            // The file is invalid. The scheme may be updated partially, so replace all of it.
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to load \"" + colorsFile + "\"", e);
            TerminalColors.COLOR_SCHEME.updateWith(loadThemeProperties(context, theme));
        }

        // This is also called when a session is added. Do not reset colors set by programs then.
        if (Arrays.equals(oldColors, TerminalColors.COLOR_SCHEME.mDefaultColors)) return;

        for (TermuxSession session : sessions) {
            // Is null until the session is shown for the first time, and then starts with the new colors.
            TerminalEmulator emulator = session.getTerminalSession().getEmulator();
            if (emulator != null) emulator.mColors.reset();
        }
    }

    /** Get the terminal colors of {@code theme}, without those of the user. */
    @NonNull
    public static int[] getThemeColors(@NonNull Context context, @NonNull OmaTermTheme theme) {
        TerminalColorScheme scheme = new TerminalColorScheme();
        scheme.updateWith(loadThemeProperties(context, theme));
        return scheme.mDefaultColors;
    }

    @NonNull
    private static Properties loadThemeProperties(@NonNull Context context, @NonNull OmaTermTheme theme) {
        Properties properties = new Properties();
        try (InputStream in = context.getResources().openRawResource(theme.getTerminalColors())) {
            properties.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load the colors of " + theme.getId(), e);
        }
        return properties;
    }

    /** Load the colors of {@code theme}, each overridden by the one in the user's {@code colorsFile} if it is set. */
    @NonNull
    @VisibleForTesting
    static Properties loadProperties(@NonNull Context context, @NonNull OmaTermTheme theme,
                                     @NonNull File colorsFile) throws IOException {
        Properties properties = loadThemeProperties(context, theme);

        if (colorsFile.isFile()) {
            Properties userProperties = new Properties();
            try (InputStream in = new FileInputStream(colorsFile)) {
                userProperties.load(in);
            }

            // The cursor of the theme may not be visible on a custom background, so let
            // TerminalColorScheme.setCursorColorForBackground() choose a contrasting one.
            if (userProperties.containsKey("background"))
                properties.remove("cursor");

            properties.putAll(userProperties);
        }

        return properties;
    }

}
