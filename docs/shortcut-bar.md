# Shortcut bar

The shortcut bar is shown below the terminal and stays above the software keyboard.

| Shortcut | Action |
| --- | --- |
| CLI | Starts or resumes the CLI workspace. Long press to choose a CLI profile |
| Shell | Returns to the most recently used local shell, and starts one only if there is none |
| SSH | Resumes or connects to the remembered host, or asks for one. Long press to choose a host for a new session |
| [Assistant](chatgpt.md) | Opens the Assistant. Long press to choose a conversation |
| Sessions | Opens or closes the session drawer |
| More | Opens the [More menu](#more-menu). Always shown on the right |

This is the default. A customized bar is kept as it is, also if it does not have Assistant.

**CLI** and **Assistant** were named WATTS and ChatGPT up to v0.5.0. The stored ids are unchanged (`watts` and `chatgpt`), so existing configurations are kept.

### Sessions list

The **+** button of the drawer starts a new session. Long press it to name the session or to start a recovery session.
**Terminal settings** at the bottom opens **Settings → Terminal**. New local shells are named `Shell [1]`, `Shell [2]` and so
on, using the lowest free positive number. Existing shell names, custom names, and SSH and CLI profile names are kept. Icons show whether a session is a local shell, SSH, CLI, recovery or another command.

Each session has a close button (**X**). An exited session is removed immediately. For a running session, confirmation
closes the session in that row. Cancel keeps it running. Closing the active session selects a neighbouring session, and
closing another session keeps the active one selected. Closing the final session dismisses the drawer and shows
**Start a shell** in the open app. Notification **Exit** still closes the app. A background session without a process
must be opened before it can be closed.

A line above the terminal shows the OmaTerm version and the name of the current session. The soft keyboard is hidden when the
app is started; tap the terminal to show it.

## Navigation settings

**Settings → Navigation** configures the shortcut bar and the More menu. Tap an action to show or hide it, and use the arrows
to move it. The terminal uses the changes when you return to it. Running sessions are not affected.

- **Shortcut bar:** one to five of CLI, Shell, SSH, Sessions and Assistant. With More, these are up to six positions, of 53dp
  each on a 320dp wide screen. Labels that are too long, like with a large font, are shortened.
- **More menu:** any of the actions below, in any order.
- **More** is always the last shortcut, and **Settings** the last entry of the More menu. They cannot be hidden or moved.
- A shortcut that is not in the bar is always in the More menu, so that it stays accessible.
- Long press **Assistant** to choose a destination. **Assistant conversations** is also available in More by default.
  Without the shortcut, both Assistant actions stay in More.
- **Restore defaults** resets the order and visibility of both.

## More menu

The default order is Set session name, Recovery session, Show extra keys, Keyboard, Copy transcript, Paste, Enter, Clear,
Assistant conversations and Settings. Assistant is also included if it is absent from the bar. See
[terminal actions](terminal.md) for **Copy transcript** and **Clear**. A customized menu keeps the order and visibility
of its existing actions. New entries are inserted after their default predecessors, including Enter immediately after
Paste in the saved order.

To submit a command or prompt on a phone with the keyboard hidden, choose **More → Paste**, review the text, then
choose **More → Enter**. Enter sends the same key as a terminal keyboard and leaves the clipboard and keyboard alone.
It works with terminal sessions for local shells, SSH, WATTS, Codex and Claude Code. Enter is a More-only action and can
be moved or hidden in **Settings → Navigation**. It is disabled when there is no active terminal ready for input.

For v0.6.2, tap the active terminal to open the software keyboard, including when an interactive program has enabled
mouse reporting. **More → Keyboard** also works once the terminal is ready for input. CLI, Shell, SSH and Sessions
navigation leave a hidden keyboard hidden. These changes still need physical Galaxy M51 acceptance.

These are hidden by default: Select URL, Share transcript, Autofill username, Autofill password, Reset terminal, Kill process,
Keep screen on, Help, Report issue, and the shortcuts of the bar. The autofill actions only appear if autofill is enabled in
Android. Kill process and Report issue ask first, as before.

The hidden terminal actions are also in the context menu of the terminal, whatever is configured here: select text and tap
**More** in its toolbar, or right-click with a mouse. **Share selected text** is only there, and Copy transcript and Clear are
only in the More menu. The entry **Style**, for the
Termux:Styling plugin, was removed: use [**Settings → Themes**](themes.md).

A long press is only available in the bar. To change a remembered choice of CLI or SSH that is only in the More menu, use
**Settings → CLI** or **Settings → SSH**.

## CLI

The lightning-bolt shortcut starts interactive terminal sessions. **WATTS** keeps its Remote and Local options.
**Codex** (`codex`) and **Claude Code** (`claude`) default to Remote and can be configured for Local.
Add, edit or delete custom profiles in **Settings → CLI**. Each profile has a display name, execution mode, executable,
optional arguments and working directory, plus an optional SSH host for Remote. **Settings → SSH** manages the host list.

- **Local** runs directly with an argument vector. Enter an absolute executable path, a path beginning with `~/` or
  `$PREFIX/`, or a command name from the Termux prefix's `bin` directory. The selector marks missing or non-runnable
  local executables as unavailable.
- **Remote** requests a PTY through OpenSSH. The server's non-interactive command environment must find a bare
  executable name. Use an absolute path or a path beginning with `~/` if it is outside that environment's `PATH`.
  Generic profiles and WATTS configurations with arguments or a working directory use POSIX shell syntax on the
  remote host. Existing simple WATTS commands retain their command form.
- Enter **one literal argument per line**. For an argument containing spaces, type the spaces directly.
  An optional working directory may be absolute or home-relative, with `$PREFIX/` also available locally. With a blank
  directory, local launches use the usual terminal working directory and remote launches use the SSH default.
  Spaces and shell metacharacters in profile fields are passed literally. The supported home and prefix paths are
  expanded for their respective environments. The host's SSH config, keys and host-key verification apply as usual.
  A host configured with SSH `RemoteCommand` needs a separate SSH entry for launching a profile.

The first tap opens the selector if no selection is remembered. A normal tap returns to the selected running session,
including after activity recreation. Long press opens the selector, with the host picker available for Remote.
Matching profile, mode, host and launch command resume the existing session. A different profile or configuration can
run alongside it. Ordinary Shell and SSH sessions are tracked separately.

**Remember across app restarts** saves the selection after a short startup grace period. A launch that exits during
that period is skipped. If a newly saved session later reports a positive exit status, OmaTerm restores the previous
default if the saved selection is still current. The terminal cannot distinguish a late startup failure from a
nonzero exit after successful use. Remote errors leave the transcript available. Tap CLI to retry the remembered
profile or long press to choose a profile or host.

**Settings → CLI → Reset remembered selection** clears the workspace and saved selections. Profile changes can
invalidate the workspace selection. Running terminals remain available from **Sessions** after a reset, edit or deletion.

### Existing WATTS installations

**Settings → CLI → WATTS defaults** exposes the original settings. The original remembered mode, host and paths carry
forward. The local executable resolves from the app setting, then from `watts-cli-path` in `termux.properties`, then
from `$PREFIX/bin/watts-cli`. Clear the app setting in **WATTS defaults** to restore that precedence. The remote
executable defaults to `watts-cli`. Use the **WATTS · Remote** and **WATTS · Local** rows to set arguments and a working
directory.

### Interactive access and acceptance

OmaTerm launches interactive terminal programs. WATTS orchestrates external engineering agents through headless
execution using `codex exec` and `claude -p`. Provider setup and authentication remain in the installed CLIs.

The owner verified interactive Codex by running `codex` in an ordinary OmaTerm SSH session to the ThinkPad.
Automatic profile launch and Claude Code compatibility still need manual acceptance. On the emulator, check:

- Existing WATTS settings on upgrade and working Remote and Local paths where installed.
- The selector and profile editor in portrait and landscape, with a keyboard, large font, and enough profiles to scroll.
- Codex over SSH via the configured executable path, a separate WATTS session, and independent Shell and SSH entries.
- Resume, long press, optional restart persistence, reset, editing and deletion with terminals running.
- Missing local and remote executables, an unreachable host, and retry after correcting the configuration.
- Claude Code in an environment where it is installed.

Repeat the release acceptance flow on the physical Galaxy M51 before v0.6.0.

## SSH

This needs a working `openssh` package. Before SSH or a remote CLI profile connects, OmaTerm runs `ssh -V` in the background, since an
installed `ssh` can still fail to start. A successful result is reused until ssh, a library or the package database changes.

| Result | What OmaTerm offers, in a visible terminal session and only after you confirm |
| --- | --- |
| Missing | `apt-get update && apt-get install openssh openssl` |
| Fails to load OpenSSL (`libcrypto` or `libssl`) | `apt-get update && apt-get install --reinstall openssl openssh` |
| Fails otherwise | `apt-get update && apt-get install --reinstall openssh` |
| Check did not finish in 10 seconds | Nothing is changed. Check again, or connect anyway |

`apt` still asks before it changes anything, and can upgrade or add other packages that these need. Read its list. Nothing
else is upgraded, and keys, `known_hosts` and SSH configuration are not touched. The openssl package is named, since openssh
does not require a recent enough version of it. When the session ends, `ssh -V` runs again, and only that shows whether it
worked. While an installation runs, the shortcuts show it instead of starting another one. Local profiles can start without SSH.

Hosts are read from literal `Host` names in `~/.ssh/config`.
Patterns are skipped and `Include` is not followed, but included hosts can still be entered by name.

Tap a host to connect to it. Each one is shown with its user, port and source, as far as OmaTerm knows them. Select
**Remember my selection** first to skip the picker next time. A host that you enter is always saved, so that it is in the list
the next time. Up to v0.5.0, it was only saved if it was also remembered, and otherwise lost. Long press
**SSH** to choose a host and start a new session, including for the remembered host. The remembered choice is kept unless
you select the option again. To forget it, set **Settings → SSH → Default host** to **Ask every time**.
**Manage hosts** opens the same settings.

A tap on **SSH** with a remembered host switches to a matching running ordinary SSH session. OmaTerm matches the original
SSH arguments, including the destination or alias, explicit user and port. If several sessions match, the current one takes
priority, followed by the last match in the sidebar. With no running match, OmaTerm checks OpenSSH before connecting.
Use the picker to start a fresh connection after editing options behind an existing SSH config alias.

SSH and remote CLI profiles remember hosts separately. The host picker initially enables remembering when a profile has no configured host.

**Settings → SSH** lists these hosts, and lets you add, edit and remove saved ones. Saved hosts only contain a destination,
and belong to the app: they are not written to `~/.ssh/config`. For keys or other options, add a `Host` there instead.
Editing a saved host updates the SSH shortcut and profile references. Removing it clears those references, unless
`~/.ssh/config` has the same name. SSH also asks again if its host is no longer in `~/.ssh/config`.

The accepted format is `[user@]host[:port]`, with IPv6 addresses in brackets, like `me@[fe80::1%wlan0]:22`. Names may only
contain letters, digits, `.`, `_` and `-`, plus `+` in the user. For any other user name, such as `DOMAIN\user`, add a
host with a `User` line to `~/.ssh/config`. The host is passed to `ssh` as an argument and never through a shell.

## Extra keys

The traditional extra keys are hidden by default. Use **More → Show extra keys** to restore them above the shortcut bar.
The choice is saved, and the `extra-keys` property still applies. A choice saved by an earlier version is kept, but if the
extra keys were never toggled there is no saved choice, so they will be hidden.

If `extra-keys` is set to a layout without keys, like `extra-keys = []`, there is nothing to show. **Show extra keys** then
offers to use the default keys instead. That choice is saved in the app preferences: `termux.properties` is not changed,
and a layout with keys always takes precedence. Use **Hide extra keys** to hide the default keys again.

## Recovery session

**More → Recovery session** starts the same failsafe session as upstream Termux, for repairing an installation in which the
normal shell no longer starts.

## Implementation

- **`NavigationAction`** is the registry of the actions, with a stable ID, label and icon for each.
- **`NavigationSettings`** stores the order and visibility in the private `omaterm_navigation` preferences, with one value for
  each menu. Unknown, repeated and invalid entries are ignored. Missing actions, like those of a later version, get their default
  position. A menu with the default configuration is not stored, so it follows changes of the defaults.
- **`ShortcutBarController`** shows both menus, decides which actions are available, and runs them with the existing handlers.

To add an action, add it to `NavigationAction`, to the defaults in `NavigationSettings.Menu`, and to the handlers in
`ShortcutBarController`. `NavigationDispatchTest` fails if it has no handler.

## Validation status of the navigation settings

**OMA-013 (v0.5.1), not run yet:** the tests for five shortcuts, the new labels, closing sessions (`SessionCloseTest`) and saving
entered hosts were written, but neither they nor a build have been run. Six positions and the close buttons need a check on a
device, with all themes, TalkBack and a large font. The results below are from v0.5.0.

**Automated:** the full Gradle regression suite and the debug APK build passed, reported by the owner and recorded on
2026-12-31, including [Copy transcript and Clear](terminal.md#validation-status). Covered by `NavigationSettingsTest`, `NavigationPreferencesTest`, `NavigationDispatchTest`, `ShortcutBarTest` and
`SettingsNavigationTest`: defaults, order, persistence, recovery, locked entries, restoring defaults, access to hidden
shortcuts, handlers, and the confirmation of Kill process.

**On a device**, no results recorded:

- Every action from the More menu, and the confirmations of Kill process and Report issue.
- Changing the settings with running shell, SSH and WATTS sessions, which must keep their PIDs.
- The More menu with all actions: scrolling, icons and labels, in portrait and landscape.
- TalkBack, keyboard navigation, narrow and wide screens, large fonts, and all four themes.
- The configuration after a restart of the app, and after an update.


### Galaxy M51 keyboard acceptance

OMA-016D removes the automatic IME requests from terminal focus and activity resume. The terminal tap handler now
requests the IME for touch even when the running program uses mouse reporting. It still forwards the mouse events.
Simulated Android tests can observe these requests. Check the actual keyboard and text entry on the Galaxy M51.

- With the keyboard hidden, cold-start OmaTerm, return from Settings, and use CLI, Shell, Sessions and SSH. Check first-time choosers, resumed sessions, drawer row selection and return from the Assistant. The keyboard should stay hidden throughout.
- Tap the input area and type into a local shell, an ordinary SSH shell, and interactive Codex, Claude Code and WATTS sessions. Use the available local and remote profiles. Confirm the keyboard opens, typing reaches the active session, and a mouse-aware program still receives touch clicks.
- Leave a draft without pressing Enter in two workspaces. Switch away and back. Confirm both drafts remain in their original session, the processes continue running, and the keyboard stays hidden when dismissed before switching.
- With the keyboard hidden, use **More → Paste** and verify it inserts text. Use **More → Enter** to submit separately. Use **More → Keyboard** to show and hide the keyboard.
- Check a physical keyboard immediately after changing sessions. Test long-press selection, dragging selection handles, scrolling, pinch zoom, and links in portrait and landscape.
- Open the embedded Assistant, tap a WebView input, and check text entry. Dismiss the keyboard before returning to the terminal, then confirm that returning leaves it hidden.
- Close the final session. Check that taps in the empty workspace leave the keyboard hidden, **More → Keyboard** is unavailable, and **Start a shell** opens a shell with the keyboard hidden until tapped.


### Galaxy M51 terminal acceptance

OMA-016E uses the emulator’s existing screen blanking and scrollback operations. Clear affects the selected
session, including the saved normal screen beneath an alternate screen. The cursor stays at its current position,
so the prompt may stay blank until the shell next draws it. An app that redraws its interface can bring old text
back into the display and transcript from its own state.

- Start with no sessions. Open three shells and check `Shell [1]`, `Shell [2]` and `Shell [3]`. Close the second,
  open another, and verify the free number is reused. Rename a session and check that it and the SSH and CLI
  profiles keep their names.
- In a local shell and an SSH session, generate enough recognisable output to scroll. Copy it, scroll up and
  invoke **More → Clear**. Check that the view returns to the blank screen, pre-Clear output is gone, and the
  clipboard still holds the previous copy. Copy again while empty, then generate and copy fresh output.
  Repeat while selecting text and verify the old selection disappears.
- Switch to a second session with its own output and copy its transcript. Check that the first session’s Clear
  left it intact. In the cleared session, verify the same PID or SSH connection, current directory, a shell
  environment variable, and command recall. Repeat during a running command and check that it completes.
- Clear in an active Codex or Claude Code conversation and in an alternate-screen app such as vim. Confirm the
  app still accepts input, any conversation retains its context, and returning from the alternate screen does
  not restore the erased shell output. Observe whether the app redraws old content after further input or resize.
- Try Clear on a blank terminal and with no session available. Check that the clipboard is preserved and the
  workspace remains usable.
