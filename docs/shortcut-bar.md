# Shortcut bar

The shortcut bar is shown below the terminal and stays above the software keyboard.

| Shortcut | Action |
| --- | --- |
| WATTS | Switches to the running WATTS session, or starts the configured WATTS CLI in a new one |
| Shell | Starts a normal terminal session |
| SSH | Connects to a host from `~/.ssh/config`, or to one that you enter |
| Sessions | Opens or closes the session drawer |
| More | Keyboard, extra keys, paste, session name, recovery session, terminal menu, settings |

## WATTS CLI

OmaTerm does not install or bundle the WATTS CLI. By default it runs `$PREFIX/bin/watts`. To use another path, set it
in `~/.termux/termux.properties` (or whichever properties file you already use):

```properties
watts-cli-path=~/bin/watts
```

The path must be absolute, or start with `~/` or `$PREFIX/`, and the file must be executable. Arguments are not
supported. The file is run directly rather than from a login shell, so `~/.profile` is not read. If the CLI needs that
environment, arguments, or has a `#!/usr/bin/env` shebang, point the property to a wrapper script:

```sh
#!/data/data/com.termux/files/usr/bin/bash -l
exec watts "$@"
```

Do not name the wrapper `watts` if its directory comes first in `PATH`, since it would then run itself.

## SSH

This needs the `openssh` package (`pkg install openssh`). Hosts are read from literal `Host` names in `~/.ssh/config`.
Patterns are skipped and `Include` is not followed, but included hosts can still be entered by name.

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

**More → Recovery session (failsafe)** starts the same failsafe session as upstream Termux, for repairing an installation
in which the normal shell no longer starts.
