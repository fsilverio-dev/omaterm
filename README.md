# OmaTerm

**The planned W.A.T.T.S. Mobile terminal environment — an Omarchy-inspired Android fork of [Termux](https://github.com/termux/termux-app).**

> **Status: pre-alpha — [v0.6.0](https://github.com/fsilverio-dev/omaterm/tree/v0.6.0) is the latest private-use release.** [PR #16](https://github.com/fsilverio-dev/omaterm/pull/16) is merged; all four GitHub CI workflows passed. The maintainer recorded 709 passing automated test executions, core emulator acceptance, and successful publication to the private updater (version code `100004`). The native update and functional acceptance on the Galaxy M51 remain pending for v0.6.0. Regular browser-owned Custom Tabs are supported; embedded authentication and Partial Custom Tab resizing remain experimental. OmaTerm is for personal use: there is no public APK distribution. Do not install experimental APKs over a working Termux setup without a tested backup and signing/migration plan.

OmaTerm provides the Android terminal foundation for W.A.T.T.S. Mobile. The goal is to make WATTS CLI the primary experience once configured, with a regular local shell and SSH sessions always available. The canonical [WATTS repository](https://github.com/fsilverio-dev/watts) owns the shared CLI, runtime agent, inference-provider interface, knowledge, orchestration and authority; WATTS Desktop will also use that runtime. OmaTerm owns Android presentation, session launching and platform integration, not a duplicate agent or execution engine.

OmaTerm is an **independent community project**. It is not an official Termux or Omarchy release.

## Product direction — after v0.6.0

OmaTerm is evolving into a private, all-in-one Android development environment: local and remote terminals, provider-independent CLI profiles, a native Assistant, optional IDE and on-device inference. Keep the terminal functional without an account or network. WATTS remains the shared orchestration runtime; OmaTerm should reuse its interfaces and knowledge conventions rather than build a second autonomous execution engine.

The next Assistant phase is planned only after the stable v0.6.0 private release and owner acceptance on the Galaxy M51. The first Assistant launch will offer OpenAI, Anthropic, Google or **Local / Skip sign-in**; settings will permit changing the provider and credentials. Native conversations will be owned by OmaTerm, using only supported inference interfaces. Browser-backed ChatGPT remains available for existing account conversations and bookmarks, not as a mechanism for importing private history.

**Local AI** will have a recommended first-run small model (installed explicitly or supplied by a verified optional setup package, with no compulsory model weights inside the APK), local model selection/import, editable instructions and a user-extensible Markdown knowledge directory. The Assistant should retrieve relevant OmaTerm, Termux, SSH, command and library documentation for each task, then gradually learn to propose and use supported app capabilities with explicit approval for consequential operations. Local context stays local unless the user explicitly chooses to send it to a remote provider. See the [post-v0.6.0 Assistant and local AI plan](ROADMAP.md#post-v060--native-assistant-and-local-ai).

## Scope

- **Visual-first:** Native Android UI styling, icons, spacing, extra-key appearance, terminal palettes, and session presentation.
- **Four themes:** **Everforest** (default), **Solitude**, **Ethereal** and **Tokyo Night**, with the colour values of Omarchy 4.6.3-1.
- **Preserve the engine:** Avoid changes to terminal emulation, PTY handling, bootstrap installation, packages, Android lifecycle, security or SSH protocol behaviour.
- **WATTS integration:** Native Android-compatible Python CLI first; local inference is optional, replaceable and started on demand. Keep model weights outside the APK. Do not assume desktop PyInstaller binaries run on Android. A missing model/runtime or unavailable remote host must not prevent normal terminal use.
- **Connectivity:** Local Android shell and standards-based SSH connections to Omarchy/Arch Linux and Windows (OpenSSH), including over Tailscale. This is not a claim of platform-specific adapters.
- **Performance:** Only consider functional cleanup after an upstream baseline and reproducible measurements. Never remove code merely because it is not Omarchy-specific; retain anything that protects compatibility or stability.

## Roadmap

The detailed [implementation order](ROADMAP.md#implementation-order), verification gates and non-goals live in **[ROADMAP.md](ROADMAP.md)**. Completed milestones appear first, then planned work in priority order; milestone identifiers are unchanged.

| Milestone | Purpose | Status |
| --- | --- | --- |
| OMA-001 | Reproducible unmodified upstream APK and test baseline | Owner-accepted emulator baseline; [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1) tagged |
| OMA-002 | Everforest visual foundation | Completed: [#4](https://github.com/fsilverio-dev/omaterm/pull/4) merged, four CI checks passed, [v0.1.0](https://github.com/fsilverio-dev/omaterm/tree/v0.1.0) published as source only |
| OMA-003 | WATTS Cloud/Local session launcher, WATTS and SSH settings | Completed for v0.2.0: [#5](https://github.com/fsilverio-dev/omaterm/issues/5), [#6](https://github.com/fsilverio-dev/omaterm/pull/6) merged |
| OMA-008 | Native theme engine with four themes (OMA-008A) | Completed: [#7](https://github.com/fsilverio-dev/omaterm/pull/7) merged, GitHub CI passed, v0.3.0 tagged |
| OMA-011A | Project-scoped ChatGPT Custom Tab and navigation/terminal usability | Merged for v0.5.0 ([#13](https://github.com/fsilverio-dev/omaterm/pull/13)); signed build, CI and native upgrade validated; no established memory benefit |
| OMA-010A | Signed APK (OMA-010A1), native updater (OMA-010A2) and private distribution (OMA-010A3) | Merged for v0.4.0 ([#12](https://github.com/fsilverio-dev/omaterm/pull/12)); first in-app upgrade validated in v0.5.0 on emulator and M51; v0.6.0 physical upgrade pending |
| OMA-013 | v0.5.1 usability corrections | Merged ([#14](https://github.com/fsilverio-dev/omaterm/pull/14)); automated validation and CI passed |
| OMA-011B / OMA-014 | Assistant experiments, generic CLI profiles, SSH recovery and workspace UX | Merged for v0.6.0 ([#16](https://github.com/fsilverio-dev/omaterm/pull/16)); core emulator acceptance passed; embedded auth/resizing and M51 acceptance pending |
| OMA-004 | Android-compatible shared WATTS CLI | Planned |
| OMA-005 | On-demand local llama.cpp integration | Planned |
| OMA-006 | Shared instructions, knowledge and routing integration | Planned |
| OMA-007 | Mobile–desktop runtime connectivity | Planned |
| OMA-012 | Optional Neovim/LazyVim mobile IDE profile | Planned: [#10](https://github.com/fsilverio-dev/omaterm/issues/10); isolated profile and M51 validation before native launcher |
| OMA-010 (remaining) | Evidence-based optimization and distribution review | Planned after OMA-012. Public distribution is deferred |
| OMA-009 | Voice and hands-free interaction | **Last** |

WATTS CLI remains responsible for AI inference, model management and agent orchestration. For external engineering agents, WATTS uses headless commands such as `codex exec` and `claude -p`. OmaTerm's profiles start interactive terminal programs.

**Completed baseline:** [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) closed on 2026-12-29 after owner-confirmed emulator acceptance.

**Completed:** OMA-002, the Everforest visual foundation, published as the source-only pre-release v0.1.0.

**Completed:** [OMA-003](https://github.com/fsilverio-dev/omaterm/issues/5), the WATTS Cloud/Local launcher and its settings, for the source-only v0.2.0.

**Completed:** OMA-008A, the native theme engine, for source-only v0.3.0 ([#7](https://github.com/fsilverio-dev/omaterm/pull/7) merged; GitHub CI passed).

**Completed for private testing:** OMA-010A1, the signed release pipeline, OMA-010A2, the native updater, and OMA-010A3, private release distribution, for v0.4.0; the first signed in-app upgrade was validated in v0.5.0. See [docs/releasing.md](docs/releasing.md).

**Merged for v0.5.0–v0.6.0:** OMA-011A (Custom Tabs, configurable navigation and terminal usability), OMA-013 (usability corrections), and OMA-011B / OMA-014A–E (Assistant and terminal workspace improvements). Regular Custom Tabs remain the fallback; embedded browser authentication and resizing need further investigation. The proposed [post-v0.6.0 native Assistant and local AI plan](https://github.com/fsilverio-dev/omaterm/pull/15) is not implemented and remains subject to review and physical-device acceptance. The shared WATTS CLI, local inference, knowledge integration and optional IDE milestones remain planned; voice and hands-free interaction is last.

## Updates

**Settings → Updates** checks for releases, and downloads, verifies and installs one with a higher Android version code. They come from your own private HTTPS server, whose URL must be set first, or from the releases of this repository if you select GitHub. There is no fallback from one to the other. See [private distribution](docs/releasing.md#private-distribution) for hosting it with Tailscale Serve. Every step only runs when you tap it, and Android asks before installing. The APK must have the release certificate and the installed bootstrap variant. Debug builds cannot be updated this way. See [the behaviour and limitations](docs/releasing.md#native-updater).

## Themes

**Settings → Themes** previews and applies Everforest, Solitude, Ethereal or Tokyo Night, for both the terminal and the app. Running sessions continue. Colours in `~/.termux/colors.properties` take precedence, and OmaTerm does not change that file. See [docs/themes.md](docs/themes.md) for the palettes, their source and the limitations.

## Shortcut bar

The bar below the terminal puts **CLI** first, followed by **Shell**, **SSH**, **Sessions** and **More** by default. **Settings → Navigation** chooses and orders up to five configurable shortcuts (including Assistant), plus the pinned More menu. The fifth configurable shortcut and CLI/Assistant labels were merged in v0.5.1 ([#14](https://github.com/fsilverio-dev/omaterm/pull/14)).

**CLI** starts interactive WATTS, Codex, Claude Code and custom profiles using the local terminal or SSH. Subsequent taps return to the selected running CLI. Long press to open the selector, and configure profiles in **Settings → CLI**. Existing WATTS settings carry forward. The owner verified interactive Codex by running it in an ordinary OmaTerm SSH session to the ThinkPad. Profile launch and Claude Code still need manual acceptance. See the [CLI guide](docs/shortcut-bar.md#cli).

## Assistant

Tap **Assistant** to choose a ChatGPT destination on first use and reopen it on later taps. Long press the shortcut or use
**More → Assistant conversations** to choose again. Saved projects and links are optional and stay on the device. Regular
Custom Tabs use your browser's sign-in by default. **Settings → Assistant** offers an experimental resizable Partial Custom
Tab on compatible browsers. The separate experimental embedded view still has sign-in restrictions. See
[the Assistant guide](docs/chatgpt.md).

Closing the last shell or exiting it successfully leaves the workspace open. **Start a shell** opens a new session, and
Assistant and navigation remain available while the workspace is empty.

## Terminal actions and links

**More → Copy transcript** copies the session with its scrollback to the clipboard. **More → Clear** clears the display without sending anything to the running process: the prompt moves to the top, and earlier output stays in the scrollback. Full-screen programs are not cleared. Tap an HTTP or HTTPS link to open it in the default browser, or set `terminal-onclick-url-open=false` in `termux.properties` to disable this. These actions were merged in v0.5.0; separate end-to-end acceptance of every action is not recorded. See [docs/terminal.md](docs/terminal.md) for the behaviour and limitations.

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Welcome message

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the upstream login script shows it. The file is yours to edit or delete: an app update only replaces it if you have not changed it. Package-owned files are not changed. Run `touch ~/.hushlogin` to show no message, or move the file away to show the upstream one.

`clear` prints no OmaTerm header, since the workspace header already shows the name and version. See [docs/welcome-message.md](docs/welcome-message.md#clear).

## Build status

### v0.6.0: Assistant and CLI workspaces (OMA-011B / OMA-014)

[PR #16](https://github.com/fsilverio-dev/omaterm/pull/16) merged at [`9b7c38ac`](https://github.com/fsilverio-dev/omaterm/commit/9b7c38ace00864613bda744cd0ba55c2ccacbe78), with [v0.6.0](https://github.com/fsilverio-dev/omaterm/tree/v0.6.0) tagged and version code `100004`. It adds provider-independent interactive CLI profiles, workspace selection and empty-workspace lifecycle, an Assistant conversation selector, experimental browser presentation, and SSH health checks and recovery. All four GitHub CI workflows passed. The maintainer reported 709 passing automated test executions (347 debug, 347 release and 15 release tooling), core emulator acceptance (14/16 checks), signed artifact verification and successful private updater publication. The outstanding emulator checks involved experimental authentication and resizing; regular browser-owned Custom Tabs remain the supported fallback. M51 in-app installation and regression checks for v0.6.0 are pending. Native Assistant inference and account authentication are not delivered by this release.

### v0.5.1: usability corrections (OMA-013)

[PR #14](https://github.com/fsilverio-dev/omaterm/pull/14) merged with four successful CI workflows. It adds direct Assistant launch, five configurable shortcuts plus More, session close controls, SSH host persistence corrections, welcome-banner migration and installer retry. Automated validation passed; the original installer stall cause and separate WATTS Cloud working-directory issue were not established by that milestone.

### v0.5.0: OMA-011A, navigation and terminal usability

All three stages are implemented, and the version is set to `0.5.0` with the Android `versionCode` `100002`. The owner reported, on 2026-12-31 and before the version was changed, that AndroidX Browser 1.9.0 was resolved, that the full Gradle regression suite, the terminal emulator regression tests and the 15 release tooling tests passed, and that the debug APK was built.

**Validation:** [PR #13](https://github.com/fsilverio-dev/omaterm/pull/13) merged with all four GitHub CI workflows passing. Its acceptance record reports a signed build and native updates on both the emulator and Galaxy M51. Preliminary physical-device findings prompted the v0.5.1 follow-up; no comprehensive data-retention or memory-saving claim is made. Distribution stays private. See the [validation record](ROADMAP.md#validation-record).

### OMA-010A1, OMA-010A2 and OMA-010A3 (v0.4.0)

The signing configuration, release checks and a manually started release workflow are implemented, and the release certificate is pinned. OMA-010A3 adds a private update source and the tooling for it. The owner reported that the full Gradle regression suite and the 15 release tooling tests passed, that the signed v0.4.0 APK was built, and that the Updates page was validated visually. The private Tailscale HTTPS release server is operational.

The signed APK was installed on a physical Samsung Galaxy M51 with Android 12 (ARM64). The existing Termux home and packages were restored there, and SSH connectivity to a ThinkPad was validated. **The first real signed in-app upgrade was subsequently validated for v0.5.0 on the emulator and M51. Distribution stays private, with no public APK releases.** The Android `versionCode` now counts OmaTerm releases, which [changes `TERMUX_APP__VERSION_CODE`](docs/versioning.md#impact-on-termux_app__version_code). Read the [installation and migration risks](docs/releasing.md#installation-and-migration-risks) before installing any OmaTerm APK.

### OMA-008A (v0.3.0)

The owner accepted the theme engine. The settings regression tests and the full Gradle regression suite passed, and the debug APK was built and installed successfully. Solitude, Ethereal and Tokyo Night were validated visually with the WATTS Cloud interface. [PR #7](https://github.com/fsilverio-dev/omaterm/pull/7) is merged, its GitHub CI passed, and v0.3.0 is tagged.

Physical-device behaviour, accessibility, and whether session processes keep their PIDs when the theme changes have no recorded validation. See the [validation status](docs/themes.md#validation-status).

v0.3.0 is a source-only pre-release, like v0.1.0 and v0.2.0. The requirements below for distributing an APK still apply, and so does the open question about the [origin of the palettes](docs/themes.md#licence).

### OMA-003 (v0.2.0)

The owner accepted the launcher after regression tests and emulator validation. WATTS Cloud connected to a ThinkPad running WATTS CLI v0.3.0.dev1. [PR #6](https://github.com/fsilverio-dev/omaterm/pull/6) is merged, and v0.2.0 is tagged. See the [validation record](ROADMAP.md#validation-record).

v0.2.0 is source only, like v0.1.0. The requirements below for distributing an APK still apply.

### OMA-002 (v0.1.0)

The full Gradle test suite passes locally, including 66 app unit tests for each of the debug and release variants, and the debug APK builds and installs. [PR #4](https://github.com/fsilverio-dev/omaterm/pull/4) is merged, and its four CI checks passed. An APK built from the v0.1.0 tag was tested successfully on an emulator.

OmaTerm v0.1.0 is source only. At this historical milestone, physical keyboard and fresh-install welcome-message checks, independent signing and distribution were outstanding. See the [validation record](ROADMAP.md#validation-record) for all open items. Debug builds, including CI artifacts, are signed with a public test key and are only for testing; see [docs/versioning.md](docs/versioning.md#public-test-key). The [benchmark results](docs/benchmark-v0.1.0.md) are preliminary, and do not support a performance claim. The app also keeps an upstream compatibility version, `0.118.0`, which is explained in [docs/versioning.md](docs/versioning.md).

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

These are preliminary emulator reference measurements, not physical ARM64-device benchmarks or whole-workflow memory/SSH latency measurements. The build reported SDK XML and Gradle deprecation warnings but completed successfully. At this historical baseline, Windows SSH, physical-device compatibility, distribution signing and migration were not yet verified. Protect the working Termux installation; do not assume a locally signed `com.termux` APK can safely coexist with or replace it. No public APK distribution is claimed. Proposed performance budgets for OMA-002 still require owner approval.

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
