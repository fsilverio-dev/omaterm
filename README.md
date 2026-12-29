# OmaTerm

**An Omarchy-inspired visual fork of [Termux](https://github.com/termux/termux-app) for Android.**

> **Status: pre-alpha — local upstream-baseline debug build succeeded; runtime acceptance pending.** Do not install experimental APKs over a working Termux setup without a tested backup and signing/migration plan.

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
| OMA-001 | Reproducible unmodified upstream APK and test baseline | In progress — local debug build succeeded; device validation pending |
| OMA-002 | Everforest visual foundation | Planned |
| OMA-003 | Solitude and reusable theme framework | Planned |
| OMA-004 | Ethereal | Planned |
| OMA-005 | Tokyo Night | Planned |
| OMA-006 | Evidence-based optimization audit | Planned |
| OMA-007 | Only approved, regression-tested optimizations | Planned |
| OMA-008 | Signing, packaging and release review | Planned |

**First milestone:** [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) — build and test Termux unchanged before any UI edits.

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Build status

The intended upstream baseline is pinned at commit [`e61a5bec`](https://github.com/termux/termux-app/commit/e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d). On 2026-12-29, a local build from the `main` checkout reported `BUILD SUCCESSFUL` (1m 50s; 153 actionable tasks executed) with all four CPU architectures and a universal debug APK. The exact local source tree was not recorded in the build output, so this is preliminary build evidence, not a reproducibility or release claim. Upstream's Gradle workflow uses Java 17 and builds debug APKs via:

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

**Remaining acceptance:** Android virtual device creation failed because `avdmanager` could not load `devices.xml` from the API 36 Google APIs x86_64 system image. The emulator did not launch, and no device installation, bootstrap, shell/package manager, session or SSH test has been demonstrated. SDK XML and Gradle deprecation warnings were also reported during the successful build. Resolve the emulator issue, record the exact checkout and run the OMA-001 test matrix before tagging v0.0.1 or starting the theme work. Do not treat compilation alone as runtime acceptance.

## Development approach

- One issue and narrowly scoped pull request per milestone.
- Verify the unmodified upstream build first.
- Keep UI changes confined to Android resources and UI controllers wherever possible.
- No new telemetry, accounts, servers, package mirrors, or unnecessary dependencies.
- Measure APK size, cold start, RAM, input responsiveness and session reliability before judging optimizations.
- Routinely merge security and bug fixes from upstream after review.

## Licensing and attribution

OmaTerm is a derivative of [Termux](https://github.com/termux/termux-app), principally licensed under **GPLv3-only**. Upstream contains component-specific licensing exceptions, including Apache-2.0 code and `termux-shared` exceptions. See [LICENSE.md](LICENSE.md) and [termux-shared/LICENSE.md](termux-shared/LICENSE.md).

The OmaTerm name and original project branding do not imply endorsement by Termux or Omarchy. Theme artwork and bundled fonts must be reviewed under their respective licenses before redistribution.
