# Shortcut bar

The shortcut bar is shown below the terminal and stays above the software keyboard.

| Shortcut | Action |
| --- | --- |
| WATTS | Starts or resumes WATTS Cloud or WATTS Local. Long press to choose again if a choice was remembered |
| Shell | Starts a normal terminal session |
| SSH | Connects to the remembered host, or asks for one. Long press to choose again if a host was remembered |
| Sessions | Opens or closes the session drawer |
| More | Opens the [More menu](#more-menu). Always shown on the right |

This is the default. **[ChatGPT](chatgpt.md)** can also be a shortcut, see below.

## Navigation settings

**Settings → Navigation** configures the shortcut bar and the More menu. Tap an action to show or hide it, and use the arrows
to move it. The terminal uses the changes when you return to it. Running sessions are not affected.

- **Shortcut bar:** one to four of WATTS, Shell, SSH, Sessions and ChatGPT. If there are four, hide one before showing another.
- **More menu:** any of the actions below, in any order.
- **More** is always the last shortcut, and **Settings** the last entry of the More menu. They cannot be hidden or moved.
- A shortcut that is not in the bar is always in the More menu, so that it stays accessible.
- **Restore defaults** resets the order and visibility of both.

## More menu

By default, in this order: Set session name, Recovery session, Show extra keys, Keyboard, Copy transcript, Paste, Clear,
ChatGPT and Settings. See [terminal actions](terminal.md) for **Copy transcript** and **Clear**. If you had already changed
the menu, your order is kept: Copy transcript is added after Keyboard, and Clear after Paste.

These are hidden by default: Select URL, Share transcript, Autofill username, Autofill password, Reset terminal, Kill process,
Keep screen on, Help, Report issue, and the shortcuts of the bar. The autofill actions only appear if autofill is enabled in
Android. Kill process and Report issue ask first, as before.

The hidden terminal actions are also in the context menu of the terminal, whatever is configured here: select text and tap
**More** in its toolbar, or right-click with a mouse. **Share selected text** is only there, and Copy transcript and Clear are
only in the More menu. The entry **Style**, for the
Termux:Styling plugin, was removed: use [**Settings → Themes**](themes.md).

A long press is only available in the bar. To change a remembered choice of WATTS or SSH that is only in the More menu, use
**Settings → WATTS** or **Settings → SSH**.

## WATTS

Tapping **WATTS** offers:

- **WATTS Cloud:** runs the WATTS CLI of a remote host over SSH.
- **WATTS Local:** runs a WATTS CLI installed on this device.

Select **Remember my selection** to skip the question next time. To change it, long press **WATTS**, or use
**Settings → WATTS**, which can also reset it. After a long press, WATTS Cloud also asks for the host again.

If a session with the same command is still running, it is resumed instead of starting another one. This does not depend on
the session name, and does not include ordinary shell or SSH sessions. A session on another host, or with another remote
executable, is a different one. If the connection is lost, the remote process is not kept by OmaTerm.

### Settings and precedence

The settings are stored in the private preferences of the app. OmaTerm reads `termux.properties` and `~/.ssh/config`, but
never changes them.

| Setting | Order in which it is resolved |
| --- | --- |
| Launch mode | **Settings → WATTS**, or else ask |
| Local executable | **Settings → WATTS**, or else `watts-cli-path` in `termux.properties`, or else `$PREFIX/bin/watts-cli` |
| Remote host | **Settings → WATTS**, or else ask |
| Remote executable | **Settings → WATTS**, or else `watts-cli` |
| Host of the SSH shortcut | **Settings → SSH**, or else ask |

Executables that you have set are kept when a default changes. Earlier development builds used `watts` as the default, so
if that is shown in **Settings → WATTS** and is not what you want, clear it to use `watts-cli`.

Clear the local executable in the settings to use `watts-cli-path` again.

### WATTS Cloud

This needs the `openssh` package and a host, see [SSH](#ssh). OmaTerm runs `ssh -t [-p port] -- [user@]host executable`, so
your SSH config, keys, agent and host key verification apply as usual. Passwords and keys are not stored by OmaTerm.

The remote executable is a command name, or a path that starts with `/` or `~/`. Since SSH passes it to the remote shell,
only letters, digits, `.`, `_`, `+` and `-` are accepted in names, and no spaces or arguments. For anything else, use a
wrapper script on the host. A leading `~/` is expanded by the remote shell, so it is the home directory on that host.

- **Command not found:** SSH commands do not use a login shell, so directories such as `~/.local/bin` may not be in `PATH`.
  Set the full path, like `~/.local/bin/watts-cli`.
- **Windows hosts:** the default `cmd.exe` shell does not expand `~/`. Use a command name that is in `PATH`.
- **`RemoteCommand`:** SSH refuses to run WATTS on a host that sets this in `~/.ssh/config`. Add another `Host` without it.

### WATTS Local

OmaTerm does not install or bundle the WATTS CLI, its packages or models. By default it runs `$PREFIX/bin/watts-cli`. To use
another path, set it in **Settings → WATTS**, or in `~/.termux/termux.properties` (or whichever properties file you already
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

This needs the `openssh` package (`pkg install openssh`). Hosts are read from literal `Host` names in `~/.ssh/config`.
Patterns are skipped and `Include` is not followed, but included hosts can still be entered by name.

Tap a host to connect to it. Each one is shown with its user, port and source, as far as OmaTerm knows them. Select
**Remember my selection** first to connect directly next time. A remembered host that you entered is also saved. Long press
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

**Automated:** the full Gradle regression suite and the debug APK build passed for Stage B, reported by the owner and recorded
on 2026-12-31. This was before Copy transcript and Clear were added, whose tests are [pending](terminal.md#validation-status).
Covered by `NavigationSettingsTest`, `NavigationPreferencesTest`, `NavigationDispatchTest`, `ShortcutBarTest` and
`SettingsNavigationTest`: defaults, order, persistence, recovery, locked entries, restoring defaults, access to hidden
shortcuts, handlers, and the confirmation of Kill process.

**On a device**, no results recorded:

- Every action from the More menu, and the confirmations of Kill process and Report issue.
- Changing the settings with running shell, SSH and WATTS sessions, which must keep their PIDs.
- The More menu with all actions: scrolling, icons and labels, in portrait and landscape.
- TalkBack, keyboard navigation, narrow and wide screens, large fonts, and all four themes.
- The configuration after a restart of the app, and after an update.
