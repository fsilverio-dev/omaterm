package com.termux.app.terminal;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.chatgpt.AssistantLauncher;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.data.TermuxUrlUtils;
import com.termux.terminal.TerminalEmulator;

/** Finds and opens the web links that are tapped in the terminal. Other kinds of links are never opened by a tap. */
final class TerminalLinks {

    private static final String LOG_TAG = "TerminalLinks";

    private TerminalLinks() {}

    /**
     * Get the HTTP or HTTPS link at a position of the terminal, including one that is wrapped over multiple rows.
     *
     * @param row The row, which is negative in the scrollback.
     * @return Returns {@code null} if there is none, or if the program receives the taps as mouse events.
     */
    @Nullable
    static String findAt(@NonNull TerminalEmulator emulator, int column, int row) {
        if (emulator.isMouseTrackingActive()) return null;

        for (CharSequence url : TermuxUrlUtils.extractUrls(emulator.getScreen().getWordAtLocation(column, row))) {
            // Android only matches schemes in lower case.
            Uri uri = Uri.parse(url.toString()).normalizeScheme();
            if ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) return uri.toString();
        }
        return null;
    }

    /** @return Returns {@code false} if there is no browser that can be started. */
    static boolean open(@NonNull Context context, @NonNull String url) {
        try {
            context.startActivity(AssistantLauncher.createBrowserIntent(url));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            // The message contains the URL, which can be private.
            Logger.logError(LOG_TAG, "Failed to open the browser: " + e.getClass().getSimpleName());
            return false;
        }
    }

}
