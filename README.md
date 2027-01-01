# OmaTerm

**An Omarchy-inspired Android engineering terminal built on [Termux](https://github.com/termux/termux-app).**

> **Status: private pre-1.0 development.** The GitHub `main` baseline is v0.6.0; the maintainer has locally built and validated the v0.6.4 release candidate (`f60549c7`, Android version code `100008`). This does **not** establish that v0.6.4 has been pushed, signed, published, installed or accepted on the Galaxy M51. The previous v0.6.3 M51 tests confirmed usable terminal/SSH/remote Codex and an authenticated embedded ChatGPT session (manual Back after 2FA). OMA-017C/v0.6.4 Assistant refinements are awaiting physical acceptance. Distribution remains private; no public APK is offered.

OmaTerm is a **standalone Android terminal and mobile engineering workspace**: local shell, SSH, interactive CLI profiles, native themes, and an optional embedded/cloud Assistant. Its future **OmaTerm Local Assistant** will own OmaTerm-specific instructions, knowledge, workspace awareness and guarded mobile tools. WATTS is a **separate** engineering-orchestration system: remote WATTS profiles may already be used over SSH, but **WATTS Local integration is deferred until after OmaTerm v1.0**, and is not a prerequisite for the terminal, IDE or local Assistant. A future shared llama.cpp inference server is an optional optimization, not an architectural dependency.

OmaTerm is an independent community project, not an official Termux or Omarchy release. Preserve the upstream license and Android signing/backup precautions before installing private test APKs.

## Scope

- **Visual-first:** Native Android UI styling, icons, spacing, extra-key appearance, terminal palettes, and session presentation.
- **Four themes:** **Everforest** (default), **Solitude**, **Ethereal** and **Tokyo Night**, with the colour values of Omarchy 4.6.3-1.
- **Preserve the engine:** Avoid changes to terminal emulation, PTY handling, bootstrap installation, packages, Android lifecycle, security or SSH protocol behaviour.
- **Optional WATTS connectivity:** Existing SSH/CLI profiles may launch WATTS remotely. Native WATTS Local packaging and integration are post-v1.0 and must never block local OmaTerm use.
- **Connectivity:** Local Android shell and standards-based SSH connections to Omarchy/Arch Linux and Windows (OpenSSH), including over Tailscale. This is not a claim of platform-specific adapters.
- **Performance:** Only consider functional cleanup after an upstream baseline and reproducible measurements. Never remove code merely because it is not Omarchy-specific; retain anything that protects compatibility or stability.

## Roadmap

See [ROADMAP.md](ROADMAP.md) for scope, acceptance gates and historical milestone identifiers. Current *target versions* are planning decisions, not released capabilities.

| Target | Focus | State |
| --- | --- | --- |
| v0.6.4 | Assistant context-aware shortcuts, session continuation, icons and auth recovery | Local build/tests passed; M51 validation and signed release pending |
| v0.8.0 | Optional local Neovim/LazyVim + Everforest IDE profile (OMA-012) | Planned |
| v0.9.0 | **Independent OmaTerm Local Assistant:** llama.cpp experiment, local model, curated OmaTerm knowledge, on-demand lifecycle | Planned; previous M51 llama.cpp executable exit 139 must be resolved |
| v0.9.5 | Performance centre, memory/battery/storage benchmarking, navigation and model lifecycle controls | Planned |
| v0.9.6 | **OmaTerm Assistant engineering integration only:** workspace context, bounded tools, confirmations and offline validation | Planned; no WATTS Local dependency |
| v1.0.0 | Stable independent engineering environment, documentation, regression and physical-device acceptance | Planned |
| v1.1.0 | Optional Assistant voice-to-text input | Planned |
| v1.2.0 | Optional hands-free Assistant control with confirmation gates | Planned |
| Post-v1.0 | Optional WATTS Local integration once its runtime is ready; other advanced agent harnesses as justified | Deferred |

Older OMA-004/005/006/007 descriptions refer to WATTS-owned integrations and are retained as **historical references**, not requirements for v1.0. The new OmaTerm knowledge/tool layer borrows design patterns without duplicating WATTS ownership.

## Updates

**Settings → Updates** checks for releases, and downloads, verifies and installs one with a higher Android version code. They come from your own private HTTPS server, whose URL must be set first, or from the releases of this repository if you select GitHub. There is no fallback from one to the other. See [private distribution](docs/releasing.md#private-distribution) for hosting it with Tailscale Serve. Every step only runs when you tap it, and Android asks before installing. The APK must have the release certificate and the installed bootstrap variant. Debug builds cannot be updated this way. See [the behaviour and limitations](docs/releasing.md#native-updater).

## Themes

**Settings → Themes** previews and applies Everforest, Solitude, Ethereal or Tokyo Night, for both the terminal and the app. Running sessions continue. Colours in `~/.termux/colors.properties` take precedence, and OmaTerm does not change that file. See [docs/themes.md](docs/themes.md) for the palettes, their source and the limitations.

## Shortcut bar

The bar below the terminal puts **CLI** first, followed by **Shell**, **SSH**, **Sessions** and **More** by default. **Settings → Navigation** chooses and orders up to five configurable shortcuts (including Assistant), plus the pinned More menu. The fifth configurable shortcut and CLI/Assistant labels were merged in v0.5.1 ([#14](https://github.com/fsilverio-dev/omaterm/pull/14)).

**CLI** starts interactive WATTS, Codex, Claude Code and custom profiles using the local terminal or SSH. Subsequent taps return to the selected running CLI. Long press to open the selector, and configure profiles in **Settings → CLI**. Existing WATTS settings carry forward. The owner verified interactive Codex by running it in an ordinary OmaTerm SSH session to the ThinkPad. Profile launch and Claude Code still need manual acceptance. See the [CLI guide](docs/shortcut-bar.md#cli).

## Assistant

**Settings → Assistant** supports ChatGPT, Claude and Gemini destinations through an experimental embedded Android WebView or browser-backed fallback. The local provider selector uses themed icons. The v0.6.4 candidate adds **Continue last session** (per-provider recognised conversation/project, independently of **Remember selected assistant**), Assistant-aware More actions, and improved navigation recovery. Only recognised first-party conversation/project paths are remembered; authentication URLs and tokens are not saved as session destinations. Website reset clears embedded website data and the saved last pages; archived bookmarks remain separate.

**Physical-device status:** ChatGPT sign-in on the Galaxy M51 worked after Google 2FA with manual Back; automatic recovery introduced in v0.6.4 is unverified. Gemini worked in embedded mode. Claude embedded Google login looped and remains a known limitation; browser fallback is available, but its session is separate. Browser-owned Custom Tabs remain an alternative. The embedded view is not a lightweight native ChatGPT replacement or a promise of reduced provider memory. See [the Assistant guide](docs/chatgpt.md).

The app remains usable when no terminal session exists. Cloud Assistants require their providers' connectivity; the **offline OmaTerm Local Assistant** is planned for v0.9.0 and is independent of WATTS Local.

## Terminal actions and links

**More → Copy transcript** copies the session with its scrollback to the clipboard. **More → Clear** now sends the shell's `clear` command only in eligible ordinary local/SSH shell sessions (not managed CLI or full-screen programs). It is not a generic scrollback eraser. In Assistant, terminal-only actions including Clear and Copy transcript are disabled; Paste, Enter and Keyboard target the visible browser editor when supported. v0.6.4 Assistant action behaviour still awaits M51 acceptance. Tap an HTTP or HTTPS link to open it in the default browser, or set `terminal-onclick-url-open=false` in `termux.properties` to disable this. These actions were merged in v0.5.0; separate end-to-end acceptance of every action is not recorded. See [docs/terminal.md](docs/terminal.md) for the behaviour and limitations.

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Welcome message

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the upstream login script shows it. The file is yours to edit or delete: an app update only replaces it if you have not changed it. Package-owned files are not changed. Run `touch ~/.hushlogin` to show no message, or move the file away to show the upstream one.

`clear` prints no OmaTerm header, since the workspace header already shows the name and version. See [docs/welcome-message.md](docs/welcome-message.md#clear).

## Build and device status

**v0.6.4 candidate (local only):** OMA-017C commit `3b64ce29`, release preparation commit `f60549c7`, version `0.6.4` / version code `100008`. The maintainer reports a successful `./gradlew --offline -I /tmp/oma016e-unsigned.gradle test assembleDebug :app:lintDebug` run and all 15 distribution tooling tests. OMA-017C implementation tests reported 1,056 test executions. **These do not establish GitHub CI, signed APK publication or M51 v0.6.4 acceptance.**

**v0.6.3 M51 reference:** The previous release was manually tested with local shell, SSH, interactive remote Codex and embedded Assistant. User-observed total device RAM was approximately **2.9 GB** with these workspaces, versus approximately **1.9–2.0 GB** for a clean idle OS: an indicative 0.9–1.0 GB system-level increase, **not** OmaTerm process PSS. Earlier observations included 2.8 GB for one terminal, 2.9 GB for shell+SSH and 3.1 GB with a browser-based ChatGPT conversation; different idle baselines prevent a controlled memory-saving claim. The remote Codex process runs on the ThinkPad.

**v0.6.0 main baseline:** [PR #16](https://github.com/fsilverio-dev/omaterm/pull/16) merged, the v0.6.0 private-release source tag and version code `100004` were recorded, and GitHub CI passed. Earlier [releases and validation history](ROADMAP.md#validation-history) remain documented in the roadmap.

**Next acceptance gate:** build/sign/publish the v0.6.4 release without replacing the trusted signing identity; update the M51 in place; test Assistant More/Paste/Enter/Keyboard, per-provider continuation, auth/browser fallback and terminal keyboard/Clear; preserve existing data. Do not reset website data during sign-in tests unless intentional.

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
