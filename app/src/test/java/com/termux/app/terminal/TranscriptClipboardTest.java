package com.termux.app.terminal;

import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.ContextWrapper;

import com.termux.app.terminal.TranscriptClipboard.Result;
import com.termux.terminal.TerminalSession;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;

/** Checks what is copied for each kind of transcript, and that nothing else happens with it. */
@RunWith(RobolectricTestRunner.class)
public class TranscriptClipboardTest {

    private static final String OLD_TEXT = "copied before";

    private final Application mContext = RuntimeEnvironment.getApplication();
    private final ClipboardManager mClipboard = (ClipboardManager) mContext.getSystemService(Context.CLIPBOARD_SERVICE);

    @Before
    public void setUp() {
        mClipboard.setPrimaryClip(ClipData.newPlainText(null, OLD_TEXT));
    }

    private String getClipboardText() {
        ClipData clip = mClipboard.getPrimaryClip();
        Assert.assertNotNull(clip);
        return String.valueOf(clip.getItemAt(0).getText());
    }

    @Test
    public void testIncludesScrollback() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "1\r\n2\r\n3\r\n4\r\n5\r\n$ ");
        Assert.assertTrue(session.getEmulator().getScreen().getActiveTranscriptRows() > 0);

        Assert.assertEquals(Result.COPIED, TranscriptClipboard.copy(mContext, session));
        Assert.assertEquals("1\n2\n3\n4\n5\n$", getClipboardText());
        Assert.assertNull("Must not open the share sheet", Shadows.shadowOf(mContext).getNextStartedActivity());
    }

    @Test
    public void testExcludesOutputErasedByShellEscapeSequence() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "1\r\n2\r\n$ ");
        TerminalFixtures.append(session, "\033[3J\033[H\033[2Jfresh output");

        Assert.assertEquals(Result.COPIED, TranscriptClipboard.copy(mContext, session));
        Assert.assertEquals("fresh output", getClipboardText());
    }

    @Test
    public void testIncludesScrollbackWhenShellOnlyClearsDisplay() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "retained\r\n2\r\n3\r\n$ ");
        TerminalFixtures.append(session, "\033[H\033[2J$ ");

        Assert.assertEquals(Result.COPIED, TranscriptClipboard.copy(mContext, session));
        Assert.assertEquals("retained\n$", getClipboardText());
    }

    @Test
    public void testEmptyAndUnavailableSessionsKeepClipboard() throws Exception {
        Assert.assertEquals(Result.EMPTY,
            TranscriptClipboard.copy(mContext, TerminalFixtures.createSession(20, 3, 100)));
        Assert.assertEquals(Result.UNAVAILABLE,
            TranscriptClipboard.copy(mContext, TerminalFixtures.createSessionWithoutEmulator()));
        Assert.assertEquals(Result.UNAVAILABLE, TranscriptClipboard.copy(mContext, null));
        Assert.assertEquals(OLD_TEXT, getClipboardText());
    }

    @Test
    public void testOversizedTranscriptKeepsNewestLines() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(100, 5, 2000);
        StringBuilder output = new StringBuilder();
        for (int i = 0; i < 1500; i++) {
            output.append("line ").append(i).append(' ');
            for (int j = 0; j < 80; j++) output.append('x');
            output.append("\r\n");
        }
        TerminalFixtures.append(session, output + "end");

        Assert.assertEquals(Result.TRUNCATED, TranscriptClipboard.copy(mContext, session));
        String text = getClipboardText();
        Assert.assertTrue("length " + text.length(), text.length() <= TranscriptClipboard.MAX_LENGTH);
        Assert.assertTrue("length " + text.length(), text.length() > TranscriptClipboard.MAX_LENGTH - 200);
        Assert.assertTrue("Starts with a complete line", text.startsWith("line "));
        Assert.assertTrue(text.endsWith("x\nend"));
    }

    @Test
    public void testFailureIsReported() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "text");
        Context context = new ContextWrapper(mContext) {
            @Override
            public Object getSystemService(String name) {
                return Context.CLIPBOARD_SERVICE.equals(name) ? null : super.getSystemService(name);
            }
        };

        Assert.assertEquals(Result.FAILED, TranscriptClipboard.copy(context, session));
        Assert.assertEquals(OLD_TEXT, getClipboardText());
    }

}
