# Terminal actions and links

## Copy transcript

**More → Copy transcript** copies the text of the current session to the Android clipboard, including the available
scrollback. A message shows whether it worked. The text is not logged or shared, but like anything on the clipboard, it can
be read by the keyboard and the app in the foreground. Check it for secrets before pasting it elsewhere.

- Android limits how much can be transferred. If the transcript has more than 102,400 characters, only the newest part is
  copied, starting at a complete line, and the message says so.
- If the terminal is empty or not available, the clipboard is not changed.
- In a full-screen program such as vim, only its screen is copied, like with Share transcript.

**Share transcript** is unchanged, and hidden by default. See [navigation settings](shortcut-bar.md#navigation-settings).

## Clear

**More → Clear** clears the display. The process is not told about it, and nothing is sent to it.

- The line with the cursor, normally the prompt with your input, moves to the top. A shell would not draw it again.
- The output above it moves to the scrollback, so it can still be scrolled to, and Copy transcript includes it. The oldest
  lines are only dropped when the scrollback is full, as for any output. Rows below the cursor are discarded.
- Modes, colours, margins and the title are kept. For a full reset, use **Reset terminal**.
- **Full-screen programs** such as vim, less and tmux are not cleared, and neither are programs that have set a scroll region.
  They expect the screen to be as they have drawn it. A message explains this.

Limitations:

- Only the last line of a prompt with multiple lines is kept at the top.
- If one line without a line break fills the whole screen, there is nothing to clear above it.
- Programs that use fixed screen positions outside the alternate screen can draw in the wrong place afterwards. This can
  include the shell of a Windows host over SSH. Use the clear command of that shell instead, like `cls`.

To also delete the scrollback in local Bash, use `command clear`, see [welcome message](welcome-message.md#header-after-clear).

## Links

Tap an HTTP or HTTPS link in the terminal to open it in the default browser. This is enabled by default since v0.5.0. To
disable it, add this to `~/.termux/termux.properties`, or the properties file that you already use, and run
`termux-reload-settings`:

```properties
terminal-onclick-url-open=false
```

An existing `true` or `false` is kept. If the property is not set, also in an existing file, links can be tapped.

- Links that wrap over multiple rows are supported, also in the scrollback.
- Other links, such as `ftp:` or `file:`, are not opened by a tap, also if the property was already set to `true`.
  **Select URL** still lists them.
- While a program uses the mouse, it gets the tap and no link is opened. Use **Select URL** instead.
- Long press still selects text, and a tap elsewhere still shows the keyboard.

Limitations:

- A link is found by the word around it, up to the next space. Tapping other characters of that word also opens it, the
  first link is used if there is more than one, and punctuation directly after a link can become part of it.
- A row that is completely filled is treated as if it continues in the next one, so unrelated text can be added to a link.
- Wide characters, such as Chinese or Japanese, before a link in the same line can shift the position that is tapped.

## Implementation

- **`TerminalEmulator.clearDisplay()`** only uses the existing operations for blanking and scrolling rows.
- **`TranscriptClipboard`** copies the transcript, with the extraction and size limit of Share transcript.
- **`TerminalLinks`** finds links with the URL detection of upstream, and opens them.

## Validation status

**Automated:** the full Gradle regression suite, the terminal emulator regression tests and the debug APK build passed, reported by
the owner and recorded on 2026-12-31. Lint and the signed release build are **pending**. Covered by `ClearDisplayTest`, `ScreenBufferTest`, `TranscriptClipboardTest`, `TerminalLinksTest`, `NavigationDispatchTest`,
`NavigationSettingsTest` and `ShortcutBarTest`.

**On a device**, no results recorded:

- Clear at the prompt of a local shell, over SSH and in WATTS, with unfinished and wrapped input, and while a command runs.
  The session must keep its PID.
- Clear in vim, less and tmux, while scrolled up, and while selecting text.
- Copy transcript with a full scrollback, and pasting it in another app.
- Tapping links at different font sizes, wrapped, while scrolled up, and with `terminal-onclick-url-open=false`.
- Text selection, scrolling, the keyboard, and programs that use the mouse.
- The new icons and entries with all four themes, and with TalkBack.
