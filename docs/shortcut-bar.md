# Shortcut bar

The shortcut bar is shown below the terminal and stays above the software keyboard.

| Shortcut | Action |
| --- | --- |
| CLI | Starts or resumes the CLI workspace. Long press to choose Remote or Local |
| Shell | Returns to the most recently used local shell, and starts one only if there is none |
| SSH | Connects to the remembered host, or asks for one. Long press to choose again if a host was remembered |
| [Assistant](chatgpt.md) | Opens the Assistant. Long press to choose a conversation |
| Sessions | Opens or closes the session drawer |
| More | Opens the [More menu](#more-menu). Always shown on the right |

This is the default. A customized bar is kept as it is, also if it does not have Assistant.

**CLI** and **Assistant** were named WATTS and ChatGPT up to v0.5.0. The labels no longer depend on the provider, but WATTS and
ChatGPT are still the only ones. The stored ids are unchanged (`watts` and `chatgpt`), so existing configurations are kept.

### Sessions list

The **+** button of the drawer starts a new session. Long press it to name the session or to start a recovery session.
**Terminal settings** at the bottom opens **Settings → Terminal**. New local shells are named `Shell [0]`, `Shell [1]` and so
on, with the lowest free number. Icons show whether a session is a local shell, SSH, CLI, recovery or another command.

Each session has a close button (**X**). An exited session is closed immediately, and a running one after
confirming to kill it. Closing another session does not switch the current one. Closing the last one shows an empty workspace
with **Start a shell**; the app stays open. A session that another app started in the background and that was never opened has
no process yet, and must be opened before it can be closed.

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
- While **Assistant** is in the bar, the More menu shows neither it nor **Assistant conversations**: long press the shortcut,
  or use the switch button of the embedded view. Without the shortcut, both are in the More menu.
- **Restore defaults** resets the order and visibility of both.

## More menu

By default, in this order: Set session name, Recovery session, Show extra keys, Keyboard, Copy transcript, Paste, Clear
and Settings, plus Assistant and Assistant conversations if Assistant is not in the bar. See [terminal actions](terminal.md) for **Copy transcript** and **Clear**. If you
had already changed the menu, your order is kept: Copy transcript is added after Keyboard, Clear after Paste, and Assistant
conversations after Assistant.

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

WATTS is the current provider. The **CLI** selector offers two execution modes:

- **Remote** runs WATTS Cloud on an SSH host.
- **Local** runs WATTS on this device. If its executable is missing or cannot be run, the selector disables Local.
  Open **Settings** from the selector to configure the executable. Availability is checked each time the selector opens.

The first tap opens the selector unless a preferred mode is saved. After launching or resuming a session, **CLI**
returns to that session while it is running, including after the activity is recreated. Switching to Shell, Assistant,
SSH, Settings or Sessions leaves the CLI process running. Select **Remember across app restarts** to save the mode as
the default for future launches. **Settings → CLI → Reset remembered selection** clears both choices. The next tap
opens the selector and existing sessions remain available.

Long press **CLI** to open the selector any time. Choosing Remote from a long press also opens the host picker.
Choosing the same command again resumes the running launcher-managed session, even if it has been renamed.
A different host or executable can have its own session. A lost SSH connection ends the local SSH session.

### Settings and precedence

The settings are stored in the private preferences of the app. OmaTerm reads `termux.properties` and `~/.ssh/config`, but
never changes them.

| Setting | Order in which it is resolved |
| --- | --- |
| Launch mode | Running CLI workspace selection, then **Settings → CLI** preference, then ask |
| Local executable | **Settings → CLI**, or else `watts-cli-path` in `termux.properties`, or else `$PREFIX/bin/watts-cli` |
| Remote host | **Settings → CLI**, or else ask |
| Remote executable | **Settings → CLI**, or else `watts-cli` |
| Host of the SSH shortcut | **Settings → SSH**, or else ask |

Executables that you have set are kept when a default changes. Earlier development builds used `watts` as the default, so
if that is shown in **Settings → CLI** and is not what you want, clear it to use `watts-cli`.

Clear the local executable in the settings to use `watts-cli-path` again.

### WATTS Cloud

This needs the `openssh` package and a host, see [SSH](#ssh). OmaTerm runs `ssh -t [-p port] -- [user@]host executable`, so
your SSH config, keys, agent and host key verification apply as usual. Passwords and keys are not stored by OmaTerm.

The remote executable is a command name, or a path that starts with `/` or `~/`. Since SSH passes it to the remote shell,
only letters, digits, `.`, `_`, `+` and `-` are accepted in names, and no spaces or arguments. For anything else, use a
wrapper script on the host. A leading `~/` is expanded by the remote shell, so it is the home directory on that host.

- **Working directory:** OmaTerm does not choose one, so the remote command starts where SSH does, normally the home directory
  of the remote user. If WATTS must run somewhere else, set the remote executable to a wrapper script on the host that changes to
  that directory first.
- **Command not found:** The executable must be available in the non-interactive SSH environment. If its directory
  is absent from that environment's `PATH`, set the remote executable to its absolute path in **Settings → CLI**.
  This resolved the reported WATTS Cloud launch failure on the reference emulator.
- **Windows hosts:** the default `cmd.exe` shell does not expand `~/`. Use a command name that is in `PATH`.
- **`RemoteCommand`:** SSH refuses to run WATTS on a host that sets this in `~/.ssh/config`. Add another `Host` without it.

### WATTS Local

OmaTerm does not install or bundle the WATTS CLI, its packages or models. By default it runs `$PREFIX/bin/watts-cli`. To use
another path, set it in **Settings → CLI**, or in `~/.termux/termux.properties` (or whichever properties file you already
use):

```properties
watts-cli-path=~/bin/watts-cli
```

The path must be absolute, or start with `~/` or `$PREFIX/`, and the file must be executable. Arguments are not
supported. The file is run directly rather than from a login shell, so `~/.profile` is not read. If the CLI needs that
environment, arguments, or has a `#!/usr/bin/env` shebang, point the property to a wrapper script:

```sh
#!/data/data/com.termux/files/usr/bin/bash -l
exec watts-cli "$@"
```

Do not name the wrapper `watts-cli` if its directory comes first in `PATH`, since it would then run itself.

## SSH

This needs a working `openssh` package. Before SSH or WATTS Cloud connect, OmaTerm runs `ssh -V` in the background, since an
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
worked. While an installation runs, the shortcuts show it instead of starting another one. WATTS Local does not need ssh.

Hosts are read from literal `Host` names in `~/.ssh/config`.
Patterns are skipped and `Include` is not followed, but included hosts can still be entered by name.

Tap a host to connect to it. Each one is shown with its user, port and source, as far as OmaTerm knows them. Select
**Remember my selection** first to connect directly next time. A host that you enter is always saved, so that it is in the list
the next time. Up to v0.5.0, it was only saved if it was also remembered, and otherwise lost. Long press
**SSH** to choose another host: the remembered one is kept unless you select the option again. To forget it, set **Settings →
SSH → Default host** to **Ask every time**. **Manage hosts** opens the same settings.

SSH and WATTS Cloud remember their hosts separately. For WATTS Cloud, the option is already selected for the first host.

**Settings → SSH** lists these hosts, and lets you add, edit and remove saved ones. Saved hosts only contain a destination,
and belong to the app: they are not written to `~/.ssh/config`. For keys or other options, add a `Host` there instead.
If SSH or WATTS Cloud remember a saved host, editing it also changes it there, and removing it makes them ask again, unless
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
