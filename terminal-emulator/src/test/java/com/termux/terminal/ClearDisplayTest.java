package com.termux.terminal;

/** Tests clearing both terminal buffers without changing the running program's terminal state. */
public class ClearDisplayTest extends TerminalTestCase {

	private void assertCleared() {
		int row = mTerminal.getCursorRow(), column = mTerminal.getCursorCol();
		mTerminal.clearDisplay();
		assertCursorAt(row, column);
		assertInvariants();
		assertEquals(0, mTerminal.getScreen().getActiveTranscriptRows());
		assertEquals("", mTerminal.getScreen().getTranscriptText());
		assertEquals("Nothing must be sent to the process", "", mOutput.getOutputAndClear());
	}

	public void testClearsVisibleOutputAndScrollback() {
		withTerminalSized(4, 3).enterString("1\r\n2\r\n3\r\n4\r\n$ ab");
		assertLinesAre("3   ", "4   ", "$ ab");
		assertHistoryStartsWith("2   ", "1   ");

		assertCleared();
		assertLinesAre("    ", "    ", "    ");
		// Pending wrap still applies to subsequent output.
		enterString("c").assertLinesAre("    ", "    ", "c   ");
		assertEquals("c", mTerminal.getScreen().getTranscriptText());
	}

	public void testEmptyTerminalCanBeClearedRepeatedly() {
		withTerminalSized(4, 3);
		assertCleared();
		assertCleared();
	}

	public void testKeepsModesMarginsStyleAndParserState() {
		withTerminalSized(4, 4).enterString("1\r\n2\033[1;3r\033[2;1H\033[42m\033[?2004h\033[?1h\033[?1000h\033[3");
		assertCleared();
		assertTrue(mTerminal.isCursorKeysApplicationMode());
		assertTrue(mTerminal.isMouseTrackingActive());

		enterString("1mX");
		assertForegroundColorAt(1, 0, 1);
		assertBackgroundColorAt(1, 0, 2);
		enterString("\033[3;1HY\r\n").assertLinesAre("X   ", "Y   ", "    ", "    ");
		mTerminal.paste("p");
		assertEquals("\033[200~p\033[201~", mOutput.getOutputAndClear());
	}

	public void testAlternateScreenAndSavedNormalScreenAreErasedAfterResize() {
		withTerminalSized(4, 3).enterString("1\r\n2\r\n3\r\n4\033[?1049h\033[Hvim\r\n~");
		resize(6, 4);
		assertCleared();
		assertTrue(mTerminal.isAlternateBufferActive());

		// A full-screen application can redraw from its own state.
		enterString("\033[Hvim");
		assertEquals("vim", mTerminal.getScreen().getTranscriptText());

		enterString("\033[?1049l");
		assertFalse(mTerminal.isAlternateBufferActive());
		assertEquals(0, mTerminal.getScreen().getActiveTranscriptRows());
		assertEquals("", mTerminal.getScreen().getTranscriptText());
	}
}
