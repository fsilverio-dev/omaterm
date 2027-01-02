# OmaTerm

**An Omarchy-inspired Android terminal and mobile engineering environment, forked from [Termux](https://github.com/termux/termux-app).**

**Preparing OmaTerm v0.7.2 (Android version code 100011).** OMA-018F implementation and independent review
are complete. The reviewer approved the implementation for release validation. The Samsung Galaxy M51
(Android 12) acceptance run is pending. The previous privately distributed baseline, v0.7.1, was validated on that device.

v0.7.2 fixes the persistent More toggle and improves Settings cleanup, navigation preferences, notification actions
and theme changes in an empty workspace. Terminal input stays responsive when the PTY stalls, and paste and keyboard
edits are queued atomically. See the [release notes and device checklist](docs/releasing.md#v072-release-preparation).

OmaTerm is an independent community project. Installation over an existing Termux installation requires a
compatible signing identity and a tested backup and migration plan. See [release and installation guidance](docs/releasing.md).

## Scope

- Local Android shell and OpenSSH sessions, including over Tailscale.
- Local and SSH CLI profiles for WATTS, Codex, Claude Code, and custom programs.
- Four themes based on Omarchy palettes, with Everforest as the default.
- A standalone offline IDE and, later, an on-device Assistant.

## Roadmap

| Version | Planned capability |
| --- | --- |
| v0.8.0 | Offline Neovim IDE |
| v0.9.0 | Local OmaTerm Assistant |
| v0.9.5 | Performance and customisation |
| v0.9.6 | Assistant engineering integration |
| v1.0.0 | Stable standalone release |
| v1.1.0 | Voice-to-text |
| v1.2.0 | Hands-free interaction |
| Post-v1.0 | WATTS Local integration |

The [milestone history and validation record](ROADMAP.md) document earlier work, including the Custom Tabs
experiment. The current cloud Assistant uses an embedded WebView.

## Updates

**Settings → Updates** checks for releases, and downloads, verifies and installs one with a higher Android version code. They come from your own private HTTPS server, whose URL must be set first, or from the releases of this repository if you select GitHub. There is no fallback from one to the other. See [private distribution](docs/releasing.md#private-distribution) for hosting it with Tailscale Serve. Every step only runs when you tap it, and Android asks before installing. The APK must have the release certificate and the installed bootstrap variant. Debug builds cannot be updated this way. See [the behaviour and limitations](docs/releasing.md#native-updater).

## Themes

**Settings → Themes** previews and applies Everforest, Solitude, Ethereal or Tokyo Night, for both the terminal and the app. Running sessions continue. Colours in `~/.termux/colors.properties` take precedence, and OmaTerm does not change that file. See [docs/themes.md](docs/themes.md) for the palettes, their source and the limitations.

## Shortcut bar

**Settings → Navigation** chooses and orders up to five shortcuts and configures the actions in More. The
default shortcuts are **CLI**, **Shell**, **SSH**, **Assistant**, and **Sessions**.

**CLI** starts interactive WATTS, Codex, Claude Code, and custom profiles locally or over SSH. Tap again to
return to the selected running CLI. Long press to open the selector, or edit profiles in **Settings → CLI**.
Existing WATTS settings carry forward. See the [CLI guide](docs/shortcut-bar.md#cli).

## Assistant

Tap **Assistant** to open ChatGPT, Claude or Google Gemini in OmaTerm. Use the provider button in the Assistant
header or long press the shortcut to switch providers. **Settings → Assistant** controls provider selection,
conversation continuation and website data reset. **Open in browser** opens the provider in your default browser.
See the [Assistant guide](docs/chatgpt.md).

Closing the last shell or exiting it successfully leaves the workspace open. **Start a shell** opens a new session, and
Assistant and navigation remain available while the workspace is empty.

## Terminal actions and links

With the Android keyboard hidden, tap **More → Paste**, review the command or prompt, then tap **More → Enter** to submit it to the active terminal. Paste and Enter are separate actions. Enter is available in More for local shells, SSH sessions, WATTS, Codex and Claude Code, and can be hidden or moved in **Settings → Navigation**.

**More → Tab** sends a terminal Tab without opening the keyboard. **More → Keyboard** toggles the keyboard for the active workspace.

**More → Copy transcript** copies the available scrollback and screen. **More → Clear** submits `clear` at a
local or SSH shell prompt. The shell redraws the prompt, and its `clear` implementation determines what stays
in scrollback. Tap an HTTP or HTTPS link to open it in the default browser, or set
`terminal-onclick-url-open=false` in `termux.properties` to disable this. See [terminal actions](docs/terminal.md).

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Welcome message

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the upstream login script shows it. The file is yours to edit or delete: an app update only replaces it if you have not changed it. Package-owned files are not changed. Run `touch ~/.hushlogin` to show no message, or move the file away to show the upstream one.

`clear` prints no OmaTerm header, since the workspace header already shows the name and version. See [docs/welcome-message.md](docs/welcome-message.md#clear).

## Build status

The following entries are historical validation records for earlier releases.

### v0.5.0: OMA-011A, navigation and terminal usability

All three stages are implemented, and the version is set to `0.5.0` with the Android `versionCode` `100002`. The owner reported, on 2026-12-31 and before the version was changed, that AndroidX Browser 1.9.0 was resolved, that the full Gradle regression suite, the terminal emulator regression tests and the 15 release tooling tests passed, and that the debug APK was built.

**Pending:** the signed build, GitHub CI, the native upgrade from v0.4.0, acceptance on the Samsung Galaxy M51, and the RAM comparison of the Custom Tab with the native ChatGPT app. No memory benefit is claimed. Distribution stays private. See the [validation record](ROADMAP.md#validation-record).

### OMA-010A1, OMA-010A2 and OMA-010A3 (v0.4.0)

The signing configuration, release checks and a manually started release workflow are implemented, and the release certificate is pinned. OMA-010A3 adds a private update source and the tooling for it. The owner reported that the full Gradle regression suite and the 15 release tooling tests passed, that the signed v0.4.0 APK was built, and that the Updates page was validated visually. The private Tailscale HTTPS release server is operational.

The signed APK was installed on a physical Samsung Galaxy M51 with Android 12 (ARM64). The existing Termux home and packages were restored there, and SSH connectivity to a ThinkPad was validated. **A real in-app version upgrade is untested. It will be validated from v0.4.0 to v0.5.0. Distribution stays private, with no public APK releases.** The Android `versionCode` now counts OmaTerm releases, which [changes `TERMUX_APP__VERSION_CODE`](docs/versioning.md#impact-on-termux_app__version_code). Read the [installation and migration risks](docs/releasing.md#installation-and-migration-risks) before installing any OmaTerm APK.

### OMA-008A (v0.3.0)

The owner accepted the theme engine. The settings regression tests and the full Gradle regression suite passed, and the debug APK was built and installed successfully. Solitude, Ethereal and Tokyo Night were validated visually with the WATTS Cloud interface. [PR #7](https://github.com/fsilverio-dev/omaterm/pull/7) is merged, its GitHub CI passed, and v0.3.0 is tagged.

Physical-device behaviour, accessibility, and whether session processes keep their PIDs when the theme changes have no recorded validation. See the [validation status](docs/themes.md#validation-status).

v0.3.0 is a source-only pre-release, like v0.1.0 and v0.2.0. The requirements below for distributing an APK still apply, and so does the open question about the [origin of the palettes](docs/themes.md#licence).

### OMA-003 (v0.2.0)

The owner accepted the launcher after regression tests and emulator validation. WATTS Cloud connected to a ThinkPad running WATTS CLI v0.3.0.dev1. [PR #6](https://github.com/fsilverio-dev/omaterm/pull/6) is merged, and v0.2.0 is tagged. See the [validation record](ROADMAP.md#validation-record).

v0.2.0 is source only, like v0.1.0. The requirements below for distributing an APK still apply.

### OMA-002 (v0.1.0)

The full Gradle test suite passes locally, including 66 app unit tests for each of the debug and release variants, and the debug APK builds and installs. [PR #4](https://github.com/fsilverio-dev/omaterm/pull/4) is merged, and its four CI checks passed. An APK built from the v0.1.0 tag was tested successfully on an emulator.

OmaTerm v0.1.0 is source only. Before any APK is distributed, the software keyboard must be validated on a physical device and the welcome message on a fresh installation, and independent APK signing and distribution must be set up. See the [validation record](ROADMAP.md#validation-record) for all open items. Debug builds, including CI artifacts, are signed with a public test key and are only for testing; see [docs/versioning.md](docs/versioning.md#public-test-key). The [benchmark results](docs/benchmark-v0.1.0.md) are preliminary, and do not support a performance claim. The app also keeps an upstream compatibility version, `0.118.0`, which is explained in [docs/versioning.md](docs/versioning.md).

### OMA-001 baseline (v0.0.1)

The upstream baseline is pinned at commit [`e61a5bec`](https://github.com/termux/termux-app/commit/e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d). On 2026-12-29, a local build from the `main` checkout reported `BUILD SUCCESSFUL` (1m 50s; 153 actionable tasks executed) with all four CPU architectures and a universal debug APK. The maintainer subsequently recorded the clean baseline checkout `261921ba8f7bcfa62e83c078e143c1fc98007c19`, now tagged [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1). See [baseline acceptance evidence](https://github.com/fsilverio-dev/omaterm/issues/1#issuecomment-8202333598). This is a source tag and local debug-build record, not a distributable release or a bit-for-bit reproducibility claim. Upstream's Gradle workflow uses Java 17 and builds debug APKs via:

```bash
./gradlew assembleDebug
```

The local output recorded these approximate on-disk sizes and SHA-256 hashes for the debug artifacts (not release APKs):

| ABI | Size (`du -h`) | SHA-256 |
| --- | --- | --- |
| armeabi-v7a | 34M | `ab4ede130bf69106fed3a7d2f8c713fb522cebc586c7525543d59e9d68999f93` |
| arm64-v8a | 37M | `058c7647fed7286279774b2f35e80199e30811a287f6294e6cacd2d0bd94e4cc` |
| x86 | 36M | `c2bb6b2cc3232dfd24eef2ffc72d2514cb50cb339474ce7056873656097bcd0a` |
| x86_64 | 37M | `cbc535d65839ee982f2100376d36e56e5fe033d5abd65ae9e2ecdad61f365267` |
| universal | 120M | `f63897c546513fe395ea522940b2df15465ba7f813882c01d43754e6f563c957` |

### OMA-001 emulator runtime acceptance

The initial virtual-device setup blocker was resolved. On 2026-12-29 the maintainer recorded successful installation, bootstrap, keyboard input, package updates/installation, OpenSSH, Git and Nano on an Android 16 (API 36) x86_64 emulator. A live Tailscale SSH session to an Omarchy host displayed the WATTS interactive CLI; WATTS ran on the remote host, not natively on Android. The owner confirmed multiple sessions, switching, background persistence and rotation passed. See [OMA-001 acceptance](https://github.com/fsilverio-dev/omaterm/issues/1#issuecomment-8202333598).

| Metric | Emulator baseline |
| --- | --- |
| Cold activity launch (`am start -W` TotalTime, three trials) | 1,541 / 1,241 / 1,319 ms; mean 1,367 ms, median 1,319 ms |
| App memory (`dumpsys meminfo`, one sample) | 69,334 KiB PSS (67.71 MiB); 213,360 KiB RSS; swap 0 |

These are preliminary emulator reference measurements, not physical ARM64-device benchmarks or whole-workflow memory/SSH latency measurements. The build reported SDK XML and Gradle deprecation warnings but completed successfully. Windows SSH and physical-device compatibility, distribution signing and migration remain unverified. Protect the working Termux installation; do not assume a locally signed `com.termux` APK can safely coexist with or replace it. No public APK distribution is claimed. Proposed performance budgets for OMA-002 still require owner approval.

## Development approach

- One issue and narrowly scoped pull request per milestone.
- Verify the unmodified upstream build first.
- Keep UI changes confined to Android resources and UI controllers wherever possible.
- No new telemetry, accounts, servers, package mirrors, or unnecessary dependencies.
- Measure APK size, cold start, RAM, input responsiveness and session reliability before judging optimizations.
- Routinely merge security and bug fixes from upstream after review.

## Licensing and attribution

OmaTerm is a derivative of [Termux](https://github.com/termux/termux-app), principally licensed under **GPLv3-only**. The full licence text is in [COPYING](COPYING). Upstream contains component-specific licensing exceptions, including Apache-2.0 code and `termux-shared` exceptions. See [LICENSE.md](LICENSE.md) and [termux-shared/LICENSE.md](termux-shared/LICENSE.md).

The Everforest colour values come from [Omarchy](https://github.com/omacom/omarchy) ([MIT](docs/licenses/omarchy-MIT.txt)), whose theme is based on [Everforest](https://github.com/sainnhe/everforest) by sainnhe ([MIT](docs/licenses/everforest-MIT.txt)). Which Everforest file or version Omarchy took its values from is not known; see the [palette provenance](docs/everforest-palette.md#licence). The values of the other themes are also from Omarchy; see [what is not verified](docs/themes.md#licence).

The OmaTerm name and original project branding do not imply endorsement by Termux or Omarchy. Theme artwork and bundled fonts must be reviewed under their respective licenses before redistribution.


### v0.6.1 — Mobile workflow improvements

- Improved embedded Assistant browser and popup handling.
- More → Enter submits terminal input without opening
  the software keyboard.
- Remembered SSH destinations resume matching sessions.
- Closing the final session reveals Start a shell.

Embedded authentication remains subject to device
validation.

Keyboard-focus improvements are planned for v0.6.2:
navigation should not automatically open the keyboard,
while tapping terminal input should activate it.
