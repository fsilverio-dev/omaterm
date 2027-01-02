package com.termux.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;

/**
 * The interface for communication between {@link TerminalSession} and its client. It is used to
 * send callbacks to the client when {@link TerminalSession} changes or for sending other
 * back data to the client like logs.
 */
public interface TerminalSessionClient {

    void onTextChanged(@NonNull TerminalSession changedSession);

    void onTitleChanged(@NonNull TerminalSession changedSession);

    void onSessionFinished(@NonNull TerminalSession finishedSession);

    void onCopyTextToClipboard(@NonNull TerminalSession session, String text);

    void onPasteTextFromClipboard(@Nullable TerminalSession session);

    /** A write could not be accepted by the session's input queue. */
    default void onInputRejected(@NonNull TerminalSession session) {
        logWarn("TerminalSession", "Terminal input queue could not accept a write");
    }

    /** A terminal reply could not be queued even with reserved capacity. */
    default void onProtocolResponseRejected(@NonNull TerminalSession session) {
        logWarn("TerminalSession", "Terminal protocol response queue exhausted");
    }

    /** The PTY failed while delivering accepted bytes. */
    default void onInputDeliveryFailed(@NonNull TerminalSession session, @NonNull IOException error) {
        logStackTraceWithMessage("TerminalSession", "Failed to deliver queued terminal input", error);
    }

    void onBell(@NonNull TerminalSession session);

    void onColorsChanged(@NonNull TerminalSession session);

    void onTerminalCursorStateChange(boolean state);

    void setTerminalShellPid(@NonNull TerminalSession session, int pid);



    Integer getTerminalCursorStyle();



    void logError(String tag, String message);

    void logWarn(String tag, String message);

    void logInfo(String tag, String message);

    void logDebug(String tag, String message);

    void logVerbose(String tag, String message);

    void logStackTraceWithMessage(String tag, String message, Exception e);

    void logStackTrace(String tag, Exception e);

    boolean hasLogLevelDebug();

    boolean hasLogLevelVerbose();

}
