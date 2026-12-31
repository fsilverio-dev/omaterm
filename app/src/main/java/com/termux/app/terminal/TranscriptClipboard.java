package com.termux.app.terminal;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.termux.R;
import com.termux.shared.data.DataUtils;
import com.termux.shared.logger.Logger;
import com.termux.shared.shell.ShellUtils;
import com.termux.terminal.TerminalSession;

/** Copies the transcript of a session to the clipboard. The text is not logged or sent anywhere else. */
final class TranscriptClipboard {

    /** The result of copying, with the message to show for it. */
    enum Result {
        COPIED(R.string.msg_transcript_copied),
        /** Only the newest part was copied, since Android cannot transfer more. */
        TRUNCATED(R.string.msg_transcript_copied_truncated),
        EMPTY(R.string.msg_transcript_empty),
        UNAVAILABLE(R.string.msg_session_unavailable),
        FAILED(R.string.error_transcript_copy_failed);

        @StringRes final int message;

        Result(@StringRes int message) {
            this.message = message;
        }
    }

    private static final String LOG_TAG = "TranscriptClipboard";

    /** The limit in characters, which is also used for Share transcript. */
    static final int MAX_LENGTH = DataUtils.TRANSACTION_SIZE_LIMIT_IN_BYTES;

    private TranscriptClipboard() {}

    /** The clipboard is only changed if the result is {@link Result#COPIED} or {@link Result#TRUNCATED}. */
    @NonNull
    static Result copy(@NonNull Context context, @Nullable TerminalSession session) {
        String text = ShellUtils.getTerminalSessionTranscriptText(session, false, true);
        if (text == null) return Result.UNAVAILABLE;
        if (text.isEmpty()) return Result.EMPTY;

        boolean isTruncated = text.length() > MAX_LENGTH;
        if (isTruncated)
            text = DataUtils.getTruncatedCommandOutput(text, MAX_LENGTH, false, true, false).trim();

        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return Result.FAILED;
        try {
            clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.title_share_transcript), text));
        } catch (RuntimeException e) {
            // Like if the transaction is too large, or if the device does not allow it.
            Logger.logError(LOG_TAG, "Failed to copy the transcript: " + e.getClass().getSimpleName());
            return Result.FAILED;
        }
        return isTruncated ? Result.TRUNCATED : Result.COPIED;
    }

}
