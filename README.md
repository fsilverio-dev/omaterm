# OmaTerm

**The planned W.A.T.T.S. Mobile terminal environment — an Omarchy-inspired Android fork of [Termux](https://github.com/termux/termux-app).**

> **Status: pre-alpha — [v0.1.0](https://github.com/fsilverio-dev/omaterm/tree/v0.1.0) is published as a source-only development pre-release.** An APK built from the tag was tested successfully on an emulator. v0.2.0 and v0.3.0, also source only, are merged and tagged. v0.4.0 prepares signed APKs, a native updater and private release distribution. The signed APK was built and installed, while a signed update is pending. OmaTerm is for personal use for now, and public APK distribution is deferred. The v0.0.1 upstream baseline was accepted on an Android 16 x86_64 emulator. There is no public APK release or physical-device acceptance. Do not install experimental APKs over a working Termux setup without a tested backup and signing/migration plan.

OmaTerm provides the Android terminal foundation for W.A.T.T.S. Mobile. The goal is to make WATTS CLI the primary experience once configured, with a regular local shell and SSH sessions always available. The canonical [WATTS repository](https://github.com/fsilverio-dev/watts) owns the shared CLI, runtime agent, inference-provider interface, knowledge, orchestration and authority; WATTS Desktop will also use that runtime. OmaTerm owns Android presentation, session launching and platform integration, not a duplicate agent or execution engine.

OmaTerm is an **independent community project**. It is not an official Termux or Omarchy release.

## Scope

- **Visual-first:** Native Android UI styling, icons, spacing, extra-key appearance, terminal palettes, and session presentation.
- **Four themes:** **Everforest** (default), **Solitude**, **Ethereal** and **Tokyo Night**, with the colour values of Omarchy 4.6.3-1.
- **Preserve the engine:** Avoid changes to terminal emulation, PTY handling, bootstrap installation, packages, Android lifecycle, security or SSH protocol behaviour.
- **WATTS integration:** Native Android-compatible Python CLI first; local inference is optional, replaceable and started on demand. Keep model weights outside the APK. Do not assume desktop PyInstaller binaries run on Android. A missing model/runtime or unavailable remote host must not prevent normal terminal use.
- **Connectivity:** Local Android shell and standards-based SSH connections to Omarchy/Arch Linux and Windows (OpenSSH), including over Tailscale. This is not a claim of platform-specific adapters.
- **Performance:** Only consider functional cleanup after an upstream baseline and reproducible measurements. Never remove code merely because it is not Omarchy-specific; retain anything that protects compatibility or stability.

## Roadmap

The detailed milestone sequence, verification gates and non-goals live in **[ROADMAP.md](ROADMAP.md)**.

| Milestone | Purpose | Status |
| --- | --- | --- |
| OMA-001 | Reproducible unmodified upstream APK and test baseline | Owner-accepted emulator baseline; [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1) tagged |
| OMA-002 | Everforest visual foundation | Completed: [#4](https://github.com/fsilverio-dev/omaterm/pull/4) merged, four CI checks passed, [v0.1.0](https://github.com/fsilverio-dev/omaterm/tree/v0.1.0) published as source only |
| OMA-003 | WATTS Cloud/Local session launcher, WATTS and SSH settings | Completed for v0.2.0: [#5](https://github.com/fsilverio-dev/omaterm/issues/5), [#6](https://github.com/fsilverio-dev/omaterm/pull/6) merged |
| OMA-004 | Android-compatible shared WATTS CLI | Planned |
| OMA-005 | On-demand local llama.cpp integration | Planned |
| OMA-006 | Shared instructions, knowledge and routing integration | Planned |
| OMA-007 | Mobile–desktop runtime connectivity | Planned |
| OMA-008 | Native theme engine with four themes (OMA-008A) | Completed for v0.3.0: [#7](https://github.com/fsilverio-dev/omaterm/pull/7) merged and tagged |
| OMA-009 | Voice and hands-free interaction | Planned |
| OMA-010 | Evidence-based optimization, update management and distribution review | **The signed release pipeline (OMA-010A1), native updater (OMA-010A2) and private distribution (OMA-010A3) are in progress for v0.4.0**. Public distribution is deferred. The rest is planned |

WATTS CLI remains responsible for AI inference, model management and agent orchestration.

**Completed baseline:** [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) closed on 2026-12-29 after owner-confirmed emulator acceptance.

**Completed:** OMA-002, the Everforest visual foundation, published as the source-only pre-release v0.1.0.

**Completed:** [OMA-003](https://github.com/fsilverio-dev/omaterm/issues/5), the WATTS Cloud/Local launcher and its settings, for the source-only v0.2.0.

**Completed:** OMA-008A, the native theme engine, for the source-only v0.3.0.

**In progress:** OMA-010A1, the signed release pipeline, OMA-010A2, the native updater, and OMA-010A3, private release distribution, for v0.4.0. See [docs/releasing.md](docs/releasing.md).

**Next:** OMA-004, the Android-compatible WATTS CLI.

## Updates

**Settings → Updates** checks for releases, and downloads, verifies and installs one with a higher Android version code. They come from your own private HTTPS server, whose URL must be set first, or from the releases of this repository if you select GitHub. There is no fallback from one to the other. See [private distribution](docs/releasing.md#private-distribution) for hosting it with Tailscale Serve. Every step only runs when you tap it, and Android asks before installing. The APK must have the release certificate and the installed bootstrap variant. Debug builds cannot be updated this way. See [the behaviour and limitations](docs/releasing.md#native-updater).

## Themes

**Settings → Themes** previews and applies Everforest, Solitude, Ethereal or Tokyo Night, for both the terminal and the app. Running sessions continue. Colours in `~/.termux/colors.properties` take precedence, and OmaTerm does not change that file. See [docs/themes.md](docs/themes.md) for the palettes, their source and the limitations.

## Shortcut bar

The bar below the terminal puts **WATTS** first, followed by **Shell**, **SSH**, **Sessions** and **More**.

**WATTS** offers WATTS Cloud, which runs the WATTS CLI of a remote host over SSH, and WATTS Local, which runs one installed on the device. The choice can be remembered, and so can the host of **SSH**, separately from that of WATTS Cloud. Long press either shortcut to choose again. Hosts and executables are configured in **Settings → WATTS** and **Settings → SSH**. The WATTS CLI is not bundled or installed by OmaTerm, and passwords and keys are not stored. See [docs/shortcut-bar.md](docs/shortcut-bar.md) for the configuration, SSH hosts and extra keys.

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Welcome message

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the upstream login script shows it. The file is yours to edit or delete, and package-owned files are not changed. Run `touch ~/.hushlogin` to show no message, or move the file away to show the upstream one.

In local Bash sessions, `clear` also shows a compact header. Use `command clear` for the standard behaviour. Other shells are not supported. See [docs/welcome-message.md](docs/welcome-message.md).

## Build status

### OMA-010A1, OMA-010A2 and OMA-010A3 (v0.4.0)

The signing configuration, release checks and a manually started release workflow are implemented, and the release certificate is pinned. For OMA-010A1 and OMA-010A2, the owner reported that all regression tests passed, that the signed APK was built and installed, and that the Updates page was validated visually. OMA-010A3 adds a private update source and the tooling for it. HTTPS connectivity to the private server was confirmed from a ThinkPad and a Samsung Galaxy M51. **The tests and builds with OMA-010A3 and a real signed update are pending, and public distribution is deferred.** The Android `versionCode` now counts OmaTerm releases, which [changes `TERMUX_APP__VERSION_CODE`](docs/versioning.md#impact-on-termux_app__version_code). Read the [installation and migration risks](docs/releasing.md#installation-and-migration-risks) before installing any OmaTerm APK.

### OMA-008A (v0.3.0)

The owner accepted the theme engine. The settings regression tests and the full Gradle regression suite passed, and the debug APK was built and installed successfully. Solitude, Ethereal and Tokyo Night were validated visually with the WATTS Cloud interface. [PR #7](https://github.com/fsilverio-dev/omaterm/pull/7) is merged, and v0.3.0 is tagged.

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
