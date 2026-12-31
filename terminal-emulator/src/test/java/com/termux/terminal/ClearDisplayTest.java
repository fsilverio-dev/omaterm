package com.termux.terminal;

/** Tests {@link TerminalEmulator#clearDisplay()}, which must not affect the program or lose the scroll history. */
public class ClearDisplayTest extends TerminalTestCase {

	private void assertCleared() {
		assertTrue(mTerminal.clearDisplay());
		assertInvariants();
		assertEquals("Nothing must be sent to the process", "", mOutput.getOutputAndClear());
	}

	private void assertNotCleared(String... lines) {
		int row = mTerminal.getCursorRow(), column = mTerminal.getCursorCol();
		assertFalse(mTerminal.clearDisplay());
		assertInvariants();
		assertLinesAre(lines);
		assertCursorAt(row, column);
		assertEquals("", mOutput.getOutputAndClear());
	}

	public void testKeepsScrollbackAndPrompt() {
		withTerminalSized(4, 3).enterString("1\r\n2\r\n3\r\n4\r\n$ ab");
		assertLinesAre("3   ", "4   ", "$ ab");
		assertHistoryStartsWith("2   ", "1   ");

		assertCleared();
		assertLinesAre("$ ab", "    ", "    ");
		assertHistoryStartsWith("4   ", "3   ", "2   ", "1   ");
		assertEquals("1\n2\n3\n4\n$ ab", mTerminal.getScreen().getTranscriptText());

		// The pending wrap of the full line is kept.
		enterString("c").assertLinesAre("$ ab", "c   ", "    ").assertCursorAt(1, 1);
	}

	public void testClearingAgainAddsNothingToScrollback() {
		withTerminalSized(4, 3).enterString("1\r\n2\r\n$ ");
		assertCleared();
		int rows = mTerminal.getScreen().getActiveTranscriptRows();
		assertCleared();
		assertEquals(rows, mTerminal.getScreen().getActiveTranscriptRows());
		assertLinesAre("$   ", "    ", "    ").assertCursorAt(0, 2);
	}

	public void testKeepsWrappedInput() {
		withTerminalSized(4, 4).enterString("1\r\n$ abcdef");
		assertLinesAre("1   ", "$ ab", "cdef", "    ");
		// Like a shell does to edit the start of the input.
		enterString("\033[A").assertCursorAt(1, 3);

		assertCleared();
		assertLinesAre("$ ab", "cdef", "    ", "    ").assertCursorAt(0, 3);
		assertLineWraps(true, false, false, false);
	}

	public void testBlanksRowsBelowCursor() {
		withTerminalSized(4, 4).enterString("1\r\n2\r\n3\r\n4\033[2;1H");
		assertCleared();
		assertLinesAre("2   ", "    ", "    ", "    ").assertCursorAt(0, 0);
		assertHistoryStartsWith("1   ");
	}

	public void testKeepsModesAndStyle() {
		// Red text on green, bracketed paste, application cursor keys and mouse reporting.
		withTerminalSized(4, 3).enterString("1\r\n2\033[31;42m\033[?2004h\033[?1h\033[?1000h");
		assertCleared();
		assertTrue(mTerminal.isCursorKeysApplicationMode());
		assertTrue(mTerminal.isMouseTrackingActive());
		assertBackgroundColorAt(2, 0, TextStyle.COLOR_INDEX_BACKGROUND);

		enterString("X");
		assertForegroundColorAt(0, 1, 1);
		assertBackgroundColorAt(0, 1, 2);
		mTerminal.paste("p");
		assertEquals("\033[200~p\033[201~", mOutput.getOutputAndClear());
	}

	public void testKeepsUnfinishedEscapeSequence() {
		withTerminalSized(4, 3).enterString("1\r\n2\033[3");
		assertCleared();
		enterString("1mX").assertLinesAre("2X  ", "    ", "    ");
		assertForegroundColorAt(0, 1, 1);
	}

	public void testAlternateBufferIsNotChanged() {
		withTerminalSized(4, 3).enterString("1\r\n2\r\n3\r\n4\033[?1049h\033[Hvim\r\n~");
		assertNotCleared("vim ", "~   ", "    ");
		assertTrue(mTerminal.isAlternateBufferActive());

		// Neither is the main buffer below it.
		enterString("\033[?1049l").assertLinesAre("2   ", "3   ", "4   ").assertHistoryStartsWith("1   ");
	}

	public void testScrollRegionIsNotChanged() {
		withTerminalSized(4, 4).enterString("1\r\n2\r\n3\r\n4\033[1;3r\033[2;1H");
		assertNotCleared("1   ", "2   ", "3   ", "4   ");
	}

}
