# Everforest palette

## Provenance

- **Source:** `themes/everforest/colors.toml` from [Omarchy](https://github.com/omacom/omarchy), read from
  `/usr/share/omarchy/themes/everforest/colors.toml` as installed by the Arch package `omarchy 4.6.3-1`.
- **ANSI and cursor mapping:** `colors.toml` names colours but does not number them. The mapping below is the one in
  Omarchy's own `default/themed/` templates (`alacritty.toml.tpl`, `ghostty.conf.tpl`, `kitty.conf.tpl`, `foot.ini.tpl`).
- **Origin:** Omarchy's theme is based on the Everforest colour scheme by [sainnhe](https://github.com/sainnhe/everforest).

Only colour values are used. No Omarchy wallpapers, fonts, icons or other artwork are included.

## Terminal colours

Defined in `app/src/main/res/raw/everforest_colors.properties`.

| Terminal colour | Omarchy key | Value |
| --- | --- | --- |
| background, color0 | `background` | `#2d353b` |
| foreground, color7 | `foreground` | `#d3c6aa` |
| cursor, color15 | `bright_foreground` | `#d3c6aa` |
| color1, color9 | `red`, `bright_red` | `#e67e80` |
| color2, color10 | `green`, `bright_green` | `#a7c080` |
| color3, color11 | `yellow`, `bright_yellow` | `#dbbc7f` |
| color4, color12 | `blue`, `bright_blue` | `#7fbbb3` |
| color5, color13 | `magenta`, `bright_magenta` | `#d699b6` |
| color6, color14 | `cyan`, `bright_cyan` | `#83c092` |
| color8 | `muted` | `#475258` |

Entries in `~/.termux/colors.properties` override these individually. If that file sets `background` but not `cursor`,
the cursor is chosen automatically to contrast with the background, as in upstream Termux.

## Interface colours

Defined in `app/src/main/res/values/colors.xml`. As in upstream, they do not follow `colors.properties`. They are the same
in the light and dark system modes, so the `night-mode` property no longer selects a light or dark appearance.

| Attribute | Use | Omarchy key | Value |
| --- | --- | --- | --- |
| `omatermColorBackground` | Windows, startup, toolbars, system bars, extra keys | `background` | `#2d353b` |
| `omatermColorDrawer` | Session drawer | - | `#21272c` |
| `omatermColorSurface` | Dialogs, popup menus, report code blocks | - | `#343f44` |
| `omatermColorSelected` | Current session, pressed extra key | `selection` | `#3d484d` |
| `omatermColorBorder` | Borders and dividers | `muted` | `#475258` |
| `omatermTextColorPrimary` | Text | `foreground` | `#d3c6aa` |
| `omatermTextColorSecondary` | Summaries, hints, disabled text | - | `#9da9a0` |
| `omatermTextColorAction` | Positive dialog buttons; the others use `omatermTextColorPrimary` | `green` | `#a7c080` |
| `omatermColorAction` | Buttons, shortcut and drawer icons | `green` | `#a7c080` |
| `omatermColorFocus` | Focused field, cursor, links, switches, active modifier key | `accent` | `#7fbbb3` |
| `omatermColorError` | Failed session | `red` | `#e67e80` |
| `omatermColorRipple` | Touch feedback | `foreground`, 20% | `#33d3c6aa` |
| `omatermColorTextHighlight` | Selected text | `accent`, 25% | `#407fbbb3` |

Colours without an Omarchy key are from the OMA-002C specification.

## Adding a theme

`Theme.OmaTerm.Base` in `app/src/main/res/values/themes.xml` maps the attributes above to the native Android, AppCompat and
Material attributes, including those of dialogs and popup menus. It contains no colours. To add a theme:

1. Add its colours, and text colour state lists like `res/color/everforest_text_primary.xml`.
2. Add a style with the parent `Theme.OmaTerm.Base` that sets every `omaterm*` attribute.
3. Use it as the parent of `Theme.TermuxApp.DayNight.DarkActionBar`.

Layouts and drawables should use native attributes like `?android:attr/textColorPrimary`, or else the `omaterm*` ones, and
not `@color/everforest_*`. The base theme is dark, so a light theme would need another base. `background_markdown_code_block`
is a colour and not an attribute, and must be updated separately.

## Licence

| Repository | Licence | Copyright notice |
| --- | --- | --- |
| [Omarchy](https://github.com/omacom/omarchy) | [MIT](licenses/omarchy-MIT.txt) | Copyright (c) David Heinemeier Hansson |
| [Everforest](https://github.com/sainnhe/everforest) | [MIT](licenses/everforest-MIT.txt) | Copyright (c) 2019 sainnhe |

The linked files are the original licences, with their copyright and permission notices. Keep them unchanged, and include
them when redistributing the colours.

The repository licences were confirmed by the OmaTerm maintainer on 2026-12-30. The metadata of the installed
`omarchy 4.6.3-1` package also declares MIT.

These are the licences of the repositories. They do not establish the history of specific files, and this is **not verified**:
Omarchy's `themes/everforest/colors.toml` has no notice of its own, and which file or version of the original project its
values were taken from is not known.
