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

## Command diagnostics

Termux plugin command input diagnostics record the runner type and argument count. Commands can still print their own
input or secrets in terminal output. Review transcripts, command output, and support reports before sharing them.

## Input when a terminal is busy

Each session has a 256 KiB input queue, allocated on its first write, and its existing PTY writer drains it in order.
The Android UI can keep processing touch and navigation while that writer waits for the terminal process. Each write
is accepted in full if it fits. A paste is one write, including its UTF-8 text and both bracketed-paste markers when
enabled. **Paste**, **Tab**, and **Enter** are separate actions. Accepted actions reach that session in order.

When a write does not fit, OmaTerm reports that the terminal could not accept input. The rejected write is not
retried. Wait for the process to read input, or paste a smaller selection. If typing or an IME submits several writes,
earlier accepted characters may already be queued. Check the input before retrying. Clipboard contents and rejected
toolbar text remain available.

Switching sessions leaves each open session's input with its own process. Closing a session cancels bytes still in
its queue. A PTY write error cancels the remaining queue and reports the delivery failure. The PTY may already have
received some input when either kind of cancellation takes effect. A keyboard or Assistant action still waiting
for focus expires on a workspace change or activity stop. SSH recovery can reuse a completed healthy probe for
the same package state, even if the request that started it expired.

## Clear

Use **More → Clear** at an empty local or ordinary SSH shell prompt. OmaTerm sends `clear` and its terminating Enter in one write. The shell redraws the prompt as usual. The installed `clear` command and terminal capabilities determine
whether scrollback is erased. **Copy transcript** copies the output that remains available after the terminal processes
the shell’s response.

Clear keeps the session and clipboard in place and leaves the keyboard hidden. It is unavailable for managed CLI
sessions, alternate screens, and empty or finished workspaces. Session metadata cannot identify the foreground program
or tell whether a shell input line already contains text. Invoke Clear only when the shell is ready for a new command.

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

- **`ShortcutBarController`** sends Clear as one terminal write, with bracketed-paste framing if enabled.
- **`TranscriptClipboard`** copies the transcript, with the extraction and size limit of Share transcript.
- **`TerminalLinks`** finds links with the URL detection of upstream, and opens them.

## Validation status

Automated coverage includes local and SSH dispatch, managed CLI and alternate-screen guards, and transcript
handling after shell erase sequences in `NavigationDispatchTest` and `TranscriptClipboardTest`.

**On a device**, no results recorded:

- [Galaxy M51 shell numbering and Clear checklist](shortcut-bar.md#galaxy-m51-terminal-acceptance).
- Copy transcript with a full scrollback, and pasting it in another app.
- Tapping links at different font sizes, wrapped, while scrolled up, and with `terminal-onclick-url-open=false`.
- Text selection, scrolling, the keyboard, and programs that use the mouse.
- The new icons and entries with all four themes, and with TalkBack.

### OMA-018F2 Galaxy M51 acceptance

- Paste a multiline UTF-8 sample larger than 8 KiB into a program that reads bracketed paste. Check accents, emoji,
  and line order. Use More to send Tab and Enter separately and verify both land after the paste.
- Let a local process or SSH application stop reading its PTY. Fill the input queue with repeat pastes and check that
  OmaTerm reports rejection and that navigation and keyboard controls remain responsive. Resume reading and confirm
  that only accepted bytes arrive, in order. Repeat while switching sessions and while closing the stalled session.
- Use the Samsung keyboard and a physical keyboard. Switch sessions midway through composition, then check that
  fresh composing text, backspace, modifier shortcuts, Tab and Enter work in the new session.
- Queue a keyboard action while a window has focus elsewhere, then change workspaces or background and recreate
  the activity. Check for delayed keyboard display and input in the new workspace. Repeat on the Assistant editor.
- Leave the SSH workspace while an SSH check is running and verify that any recovery dialog belongs to a current
  request. Check Assistant sign-in, return from the authentication popup, composer focus and session restoration
  after backgrounding.
