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

## `clear`

`clear` and **More → Clear** print nothing of OmaTerm: the line above the terminal already shows the name and version.

Earlier versions created `$PREFIX/etc/profile.d/omaterm.sh`, which showed a header after `clear` in Bash. It is now removed
on the first start without open sessions, but only if it is a script that OmaTerm created, with any version number. A file
that you changed, or a symlink, is kept. To get rid of its header, delete it. `app/src/main/res/raw/omaterm_clear.sh` is kept
to recognize it, and must not be changed.

## Limitations

- **Files of early development builds are not updated.** One that shows the version on a separate line is not recognized, so it is
  kept. To get the current one, edit the file.
- **A changed file keeps its version.** Edit it in the file, or check **Settings → About OmaTerm**.
- If another app starts a session through Termux before OmaTerm is first opened, the file is only created on a later start
  without open sessions.

The source is `app/src/main/res/raw/omaterm_motd.sh`, and `OmaTermMotd` creates and updates the file. It does not show the
name and version, since the workspace header does. **Before changing the source, copy it** to a new file and add that to
`OmaTermMotd.STOCK_SCRIPTS`. Otherwise existing files are not recognized any more. The older ones are `omaterm_motd_v1.sh`
(v0.4.0 and v0.5.0), `omaterm_motd_v2.sh` (v0.5.1) and `omaterm_motd_v3.sh` (first v0.6.0 candidate, with Assistant). A copy
of a script without a version needs an exact comparison in `isStock`, which only handles versioned ones.
