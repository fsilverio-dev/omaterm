# OmaTerm

**An Omarchy-inspired visual fork of [Termux](https://github.com/termux/termux-app) for Android.**

> **Status: pre-alpha — v0.1.0 is a source-only development pre-release.** Implementation and emulator validation are complete; PR and CI validation are pending. No APKs are published. Do not install experimental APKs over a working Termux setup without a tested backup and signing/migration plan.

OmaTerm aims to make the Android terminal feel consistent with [Omarchy](https://github.com/basecamp/omarchy), while retaining upstream Termux's reliability, shell functionality, package ecosystem, and standard SSH interoperability.

OmaTerm is an **independent community project**. It is not an official Termux or Omarchy release.

## Scope

- **Visual-first:** Native Android UI styling, icons, spacing, extra-key appearance, terminal palettes, and session presentation.
- **Four themes, implemented sequentially:** **Everforest → Solitude → Ethereal → Tokyo Night**. Source colours and assets must be verified against their official Omarchy theme repositories before implementation.
- **Preserve the engine:** Avoid changes to terminal emulation, PTY handling, bootstrap installation, packages, Android lifecycle, security or SSH protocol behaviour.
- **Connectivity:** Local Android shell and standards-based SSH connections to Omarchy/Arch Linux and Windows (OpenSSH), including over Tailscale. This is not a claim of platform-specific adapters.
- **Performance:** Only consider functional cleanup after an upstream baseline and reproducible measurements. Never remove code merely because it is not Omarchy-specific; retain anything that protects compatibility or stability.

## Roadmap

The detailed milestone sequence, verification gates and non-goals live in **[ROADMAP.md](ROADMAP.md)**.

| Milestone | Purpose | Status |
| --- | --- | --- |
| OMA-001 | Reproducible unmodified upstream APK and test baseline | Completed |
| OMA-002 | Everforest visual foundation | Implementation and emulator validation complete; PR and CI pending |
| OMA-003 | Theme settings and Solitude | Planned |
| OMA-004 | Ethereal | Planned |
| OMA-005 | Tokyo Night | Planned |
| OMA-006 | Local WATTS installation and CLI updates | Planned |
| OMA-007 | Optional llama.cpp runtime support, diagnostics and performance benchmarking | Planned |
| OMA-008 | SSH profiles and remote WATTS | Planned |
| OMA-009 | Hardware optimization profiles, based on an evidence-based audit | Planned |
| OMA-010 | OmaTerm update management, including signing and release review | Planned |

WATTS CLI remains responsible for AI inference, model management and agent orchestration.

**Current milestone:** OMA-002 — PR and CI validation of the Everforest source-only pre-release, v0.1.0.

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Welcome message

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the upstream login script shows it. The file is yours to edit or delete, and package-owned files are not changed. Run `touch ~/.hushlogin` to show no message, or move the file away to show the upstream one.

In local Bash sessions, `clear` also shows a compact header. Use `command clear` for the standard behaviour. Other shells are not supported. See [docs/welcome-message.md](docs/welcome-message.md).

## Build status

The upstream baseline (OMA-001) is complete. For OMA-002, the full Gradle test suite passes locally, and the debug APK builds and installs. PR and CI validation are pending.

OmaTerm v0.1.0 is source only. Before any APK is distributed, the software keyboard must be validated on a physical device and the welcome message on a fresh installation, and independent APK signing and distribution must be set up. See the [validation record](ROADMAP.md#validation-record) for all open items. Debug builds, including CI artifacts, are signed with a public test key and are only for testing; see [docs/versioning.md](docs/versioning.md#public-test-key). The [benchmark results](docs/benchmark-v0.1.0.md) are preliminary, and do not support a performance claim. The app also keeps an upstream compatibility version, `0.118.0`, which is explained in [docs/versioning.md](docs/versioning.md).

The baseline is pinned at commit [`e61a5bec`](https://github.com/termux/termux-app/commit/e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d). Upstream's Gradle workflow uses Java 17 and builds debug APKs via:

```bash
./gradlew assembleDebug
```

Do not treat a successful compilation alone as confirmation of a working bootstrap, shell, package manager or SSH.

## Development approach

- One issue and narrowly scoped pull request per milestone.
- Verify the unmodified upstream build first.
- Keep UI changes confined to Android resources and UI controllers wherever possible.
- No new telemetry, accounts, servers, package mirrors, or unnecessary dependencies.
- Measure APK size, cold start, RAM, input responsiveness and session reliability before judging optimizations.
- Routinely merge security and bug fixes from upstream after review.

## Licensing and attribution

OmaTerm is a derivative of [Termux](https://github.com/termux/termux-app), principally licensed under **GPLv3-only**. The full licence text is in [COPYING](COPYING). Upstream contains component-specific licensing exceptions, including Apache-2.0 code and `termux-shared` exceptions. See [LICENSE.md](LICENSE.md) and [termux-shared/LICENSE.md](termux-shared/LICENSE.md).

The Everforest colour values come from [Omarchy](https://github.com/omacom/omarchy) ([MIT](docs/licenses/omarchy-MIT.txt)), whose theme is based on [Everforest](https://github.com/sainnhe/everforest) by sainnhe ([MIT](docs/licenses/everforest-MIT.txt)). Which Everforest file or version Omarchy took its values from is not known; see the [palette provenance](docs/everforest-palette.md#licence).

The OmaTerm name and original project branding do not imply endorsement by Termux or Omarchy. Theme artwork and bundled fonts must be reviewed under their respective licenses before redistribution.
