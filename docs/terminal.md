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

## Clear

Use **More → Clear** at an empty local or ordinary SSH shell prompt. OmaTerm inserts `clear` and sends a terminal
Enter event. The shell redraws the prompt as usual. The installed `clear` command and terminal capabilities determine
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

- **`ShortcutBarController`** dispatches Clear through terminal paste and the same Enter handler as **More → Enter**.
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
