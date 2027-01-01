# Welcome message

OmaTerm shows its welcome message through the upstream Termux login script (`$PREFIX/bin/login`), which runs
`~/.termux/motd.sh` if it exists, and otherwise shows `$PREFIX/etc/motd`. The app does not write to the terminal itself.

## Ownership

| File | Owner |
| --- | --- |
| `~/.termux/motd.sh` | You. OmaTerm creates it once, and only updates it while it is exactly as OmaTerm created it |
| `$PREFIX/etc/motd`, `$PREFIX/bin/login` | The `termux-tools` package. OmaTerm does not change them |

The file is created after the bootstrap installation, or on the first start without open sessions for an existing
installation. Any file, directory or symlink already at that path is kept, including a dangling symlink. OmaTerm then
remembers this in its app preferences, so a deleted file is not created again unless the app data is cleared.

### Updates

Up to v0.5.0, the file kept the version that created it, so a file of v0.4.0 still showed `v0.4.0` after an update. Since v0.5.1,
the first session after an app update replaces the file with the current one, but only if its whole content is a script that
OmaTerm has created, with any version number. After any other change, even a space, it is never touched again. A symlink, for
example to your dotfiles, is not followed or replaced.

If the file cannot be created or updated, the error is logged, login continues with the upstream message, and it is tried again the
next time the app starts a first session.

## Customize

Edit `~/.termux/motd.sh`. It is a normal script, and the login script makes it executable if needed.

## Disable all welcome messages

```bash
touch ~/.hushlogin
```

Remove `~/.hushlogin` to show them again. The login script also skips the message if `TERMUX_HUSHLOGIN` is set in the
environment it is started with.

## Restore the upstream message

```bash
mv ~/.termux/motd.sh ~/.termux/motd.sh.omaterm
```

The login script then shows `$PREFIX/etc/motd`, which has the package manager help. Move the file back to use the OmaTerm
message again.

## Header after `clear`

In interactive local Bash sessions, `clear` also shows a compact header. The prompt below it is the normal one of the shell:

```text
>_ OmaTerm v0.5.1

~ $
```

OmaTerm creates `$PREFIX/etc/profile.d/omaterm.sh`, which defines a `clear` function. The upstream `$PREFIX/etc/profile`
reads that directory when a login shell starts, and before `~/.bashrc`. No package owns the file, and the package-owned
files, bootstrap archives and your shell configuration are not changed.

- The arguments and exit status of `clear` are kept. The header is only shown if `clear` succeeds, has no arguments or only
  `-x`, and writes to a terminal.
- `command clear` has the standard behaviour. Scripts are not affected.
- An alias or function named `clear` in `~/.bashrc` takes precedence. An alias like `clear='clear -x'` still shows the header.
- `~/.hushlogin` also hides this header, and so does `TERMUX_HUSHLOGIN` if it is set in the shell. The login script may
  unset a value it was started with, so export it in `~/.bashrc` to hide the header that way.
- To disable only this header, add `unset -f clear` to `~/.bashrc`, or delete the file. A deleted file is not created again
  unless `$PREFIX` is reinstalled or the app data is cleared.
- An app update also updates the file and its version, unless you changed it.

It takes effect in sessions started after the file is created. These keep the standard `clear`:

- **Other shells**, like Zsh, Fish and `sh`. Only Bash is supported.
- **Bash shells that are not login shells**, like one started by running `bash` in a session.
- **SSH**, both sessions on another host, and connections to `sshd` on this device.
- **WATTS and recovery sessions**, which do not start a Bash login shell. A WATTS wrapper script with `bash -l` is not
  interactive, so it is not affected either.
- **Ctrl+L**, which Bash handles itself.

The source is `app/src/main/res/raw/omaterm_clear.sh`, and `OmaTermShellIntegration` creates the file.

## Limitations

- **Files of early development builds are not updated.** One that shows the version on a separate line is not recognized, so it is
  kept. To get the current one, edit the file.
- **A changed file keeps its version.** Edit it in the file, or check **Settings → About OmaTerm**.
- If another app starts a session through Termux before OmaTerm is first opened, the file is only created on a later start
  without open sessions.

The source is `app/src/main/res/raw/omaterm_motd.sh`, and `OmaTermMotd` creates and updates the file. **Before changing the source,
copy it** to a new file like `omaterm_motd_v1.sh`, which is the one of v0.4.0 and v0.5.0, or `omaterm_motd_v2.sh`, which is
the one of v0.5.1, and add that to `OmaTermMotd.STOCK_SCRIPTS`. Otherwise existing files are not recognized any more.
