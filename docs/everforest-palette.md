# Everforest palette

Everforest is the default of the four [themes](themes.md), and the first one that was added. That page has its values, how
they are used, and how to add a theme. This one records its origin and licence.

## Provenance

- **Source:** `themes/everforest/colors.toml` from [Omarchy](https://github.com/omacom/omarchy), read from
  `/usr/share/omarchy/themes/everforest/colors.toml` as installed by the Arch package `omarchy 4.6.3-1`.
- **ANSI and cursor mapping:** `colors.toml` names colours but does not number them. The mapping is the one in
  Omarchy's own `default/themed/` templates (`alacritty.toml.tpl`, `ghostty.conf.tpl`, `kitty.conf.tpl`, `foot.ini.tpl`).
- **Origin:** Omarchy's theme is based on the Everforest colour scheme by [sainnhe](https://github.com/sainnhe/everforest).

Only colour values are used. No Omarchy wallpapers, fonts, icons or other artwork are included.

The interface colours are the same in the light and dark system modes, so the `night-mode` property does not select a light
or dark appearance. This is the case for every theme.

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
