# Themes

OmaTerm has four themes: **Everforest** (default), **Solitude**, **Ethereal** and **Tokyo Night**. Choose one in
**Settings → Themes**: tap a card to preview it, then **Apply** or **Cancel**. **Reset to Everforest** applies the default
directly.

A theme changes the terminal colours, and the interface: settings, dialogs, menus, shortcut bar, session drawer, extra
keys, system bars, report screens and the notification. Running shell, SSH and WATTS sessions continue.

## Your own terminal colours

Each colour in `~/.termux/colors.properties` takes precedence over the same one of the theme. OmaTerm only reads this file.
If it sets `background` but not `cursor`, the cursor is chosen to contrast with it, as in upstream Termux. If the file is
invalid, all of it is ignored and the error is logged. The interface does not follow it, and previews do not show it.

## Provenance

- **Source:** `/usr/share/omarchy/themes/<id>/colors.toml` for `everforest`, `solitude`, `ethereal` and `tokyo-night`, as
  installed by the Arch package `omarchy 4.6.3-1`.
- **ANSI and cursor mapping:** `colors.toml` names colours but does not number them. The numbers are from Omarchy's
  `default/themed/alacritty.toml.tpl`.

The values are copied into the app, which does not read TOML. No wallpapers, images or fonts are included.

### Terminal colours

Defined in `app/src/main/res/raw/*_colors.properties`.

| Terminal colour | Omarchy key | Everforest | Solitude | Ethereal | Tokyo Night |
| --- | --- | --- | --- | --- | --- |
| background, color0 | `background` | `#2d353b` | `#101315` | `#060b1e` | `#1a1b26` |
| foreground, color7 | `foreground` | `#d3c6aa` | `#cacccc` | `#ffcead` | `#a9b1d6` |
| cursor, color15 | `bright_foreground` | `#d3c6aa` | `#a5aeb4` | `#ffcead` | `#c0caf5` |
| color1 | `red` | `#e67e80` | `#565d60` | `#ed5b5a` | `#f7768e` |
| color2 | `green` | `#a7c080` | `#9fa5a9` | `#92a593` | `#9ece6a` |
| color3 | `yellow` | `#dbbc7f` | `#d9dbdc` | `#e9bb4f` | `#e0af68` |
| color4 | `blue` | `#7fbbb3` | `#798186` | `#7d82d9` | `#7aa2f7` |
| color5 | `magenta` | `#d699b6` | `#aeaeae` | `#c89dc1` | `#ad8ee6` |
| color6 | `cyan` | `#83c092` | `#707070` | `#a3bfd1` | `#449dab` |
| color8 | `muted` | `#475258` | `#4b4e55` | `#6d7db6` | `#414868` |
| color9 | `bright_red` | `#e67e80` | `#de6145` | `#faaaa9` | `#ff7a93` |
| color10 | `bright_green` | `#a7c080` | `#343d41` | `#c4cfc4` | `#b9f27c` |
| color11 | `bright_yellow` | `#dbbc7f` | `#c9c2b4` | `#f7dc9c` | `#ff9e64` |
| color12 | `bright_blue` | `#7fbbb3` | `#5d6367` | `#c2c4f0` | `#7da6ff` |
| color13 | `bright_magenta` | `#d699b6` | `#9a9a9a` | `#ead7e7` | `#bb9af7` |
| color14 | `bright_cyan` | `#83c092` | `#707070` | `#dfeaf0` | `#0db9d7` |

### Interface colours

Defined in `app/src/main/res/values/colors.xml`. Omarchy has no Android interface, so which key is used for what is a choice
of OmaTerm. The values are not changed.

| Attribute | Omarchy key |
| --- | --- |
| `omatermColorBackground` | `background` |
| `omatermColorDrawer` | `dark_background` |
| `omatermColorSurface` | `lighter_background` |
| `omatermColorSelected` | `selection` |
| `omatermColorBorder` | `muted` |
| `omatermColorAction`, `omatermTextColorAction` | `green` |
| `omatermColorFocus` | `accent` |
| `omatermColorError` | `red`; Solitude uses `bright_red`, since its `red` is a dark grey |
| `omatermTextColorPrimary` | `foreground`; Tokyo Night uses `bright_foreground` |
| `omatermTextColorSecondary` | `light_foreground`; Tokyo Night uses `foreground`, since its `light_foreground` is brighter than that |
| `omatermColorRipple` | Primary text colour, 20% opaque |
| `omatermColorTextHighlight` | `accent`, 25% opaque |

## Licence

The values come from [Omarchy](https://github.com/omacom/omarchy), under the [MIT licence](licenses/omarchy-MIT.txt). Keep
its notice when redistributing them. For Everforest, see also [everforest-palette.md](everforest-palette.md#licence).

**Not verified:** the `colors.toml` files have no notices of their own, and the original projects behind Solitude, Ethereal
and Tokyo Night, and any notices that they may require, have not been researched. Check this before distributing an APK.

## Implementation

- **`OmaTermTheme`** is the registry: a stable ID, title, style overlay and terminal palette for each theme. Unknown IDs
  fall back to Everforest.
- **`ThemeManager`** stores the ID in the `omaterm_appearance` preferences. It applies the overlay to every activity before
  its views are created, including those of `termux-shared`.
- **`TerminalPalette`** loads the terminal colours, and updates all running sessions if they have changed.

`Theme.OmaTerm.Base` maps the attributes above to the native ones. The manifest themes are Everforest, and the other themes
are overlays that only set the `omaterm*` attributes.

When the theme changes, visible activities are recreated at once, and others when they are started again, like the terminal
when returning from the settings. Sessions belong to `TermuxService`, and the new activity attaches to them. The terminal is
not recreated while it has no sessions, since it may be installing the bootstrap.

### Adding a theme

1. Add its interface colours, the three text colour state lists in `res/color`, and its terminal colours in `res/raw`.
2. Add a `ThemeOverlay.OmaTerm.*` style that sets every `omaterm*` attribute.
3. Add it to `OmaTermTheme`, and its expected colours to `OmaTermThemeTest` and `TerminalPaletteTest`.

The base theme is dark, so a light theme would need more changes. In layouts and drawables, use the attributes and not the
colours of a theme.

## Limitations

- The launcher icon, TV banner and startup window stay Everforest, since the system shows them without the app theme.
- The notification changes when the terminal is opened again, and not at the moment that the theme is applied.
- Colours that a program has set with escape sequences are reset when the theme changes. The program can set them again.
- Programs with their own colours, and the 240 colours after the first 16, do not follow the theme.
- In Solitude, several ANSI colours are similar greys, like in Omarchy. Its `color10` has little contrast.
- The Termux plugin apps have their own appearance.

## Acceptance criteria

| Criterion | Checked by |
| --- | --- |
| Four themes with the exact Omarchy values | `OmaTermThemeTest`, `TerminalPaletteTest` |
| The selection is stored, and unknown IDs use Everforest | `OmaTermThemeTest` |
| Settings and report activities use the selected theme from the start | `OmaTermThemeTest` |
| Preview, Apply, Cancel and Reset; the current theme is marked | `ThemesPreferencesTest` |
| Colours of the user take precedence, and their file is not changed | `TerminalPaletteTest` |
| All running sessions get the new colours, and are not replaced | `TerminalPaletteTest`; with real processes on a device |
| WATTS and SSH settings are not changed | `TerminalPaletteTest`, and the existing launcher tests |
| Returning to the terminal keeps the shell, SSH and WATTS sessions running | On a device |
| Appearance, keyboard navigation and TalkBack, on narrow and wide screens, and on Android 5 | On a device |

The table shows how each criterion is checked, and not its result.

## Validation status

The owner accepted OMA-008A for v0.3.0 on 2026-12-30:

- The settings regression tests and the full Gradle regression suite passed.
- The debug APK was built and installed successfully.
- Solitude, Ethereal and Tokyo Night were validated visually with the WATTS Cloud interface.

[PR #7](https://github.com/fsilverio-dev/omaterm/pull/7) is merged, and v0.3.0 is tagged.

**No result recorded** for these checks, which did not block the acceptance:

- Any theme on a physical device.
- Accessibility: TalkBack and keyboard navigation.
- Session processes keeping their PIDs when the theme changes, for local shell, SSH and WATTS sessions.
- Narrow and wide screens, Android 5 or 6, and `night-mode` set to `true` and `false`.

The [origin of the palettes](#licence) must still be checked before distributing an APK.
