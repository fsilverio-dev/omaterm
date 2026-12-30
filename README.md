# OmaTerm

**The planned W.A.T.T.S. Mobile terminal environment — an Omarchy-inspired Android fork of [Termux](https://github.com/termux/termux-app).**

> **Status: pre-alpha — v0.0.1 upstream baseline accepted on an Android 16 x86_64 emulator; no public APK release or physical-device acceptance.** Do not install experimental APKs over a working Termux setup without a tested backup and signing/migration plan.

OmaTerm provides the Android terminal foundation for W.A.T.T.S. Mobile. The goal is to make WATTS CLI the primary experience once configured, with a regular local shell and SSH sessions always available. The canonical [WATTS repository](https://github.com/fsilverio-dev/watts) owns the shared CLI, runtime agent, inference-provider interface, knowledge, orchestration and authority; WATTS Desktop will also use that runtime. OmaTerm owns Android presentation, session launching and platform integration, not a duplicate agent or execution engine.

OmaTerm is an **independent community project**. It is not an official Termux or Omarchy release.

## Scope

- **Visual-first:** Native Android UI styling, icons, spacing, extra-key appearance, terminal palettes, and session presentation.
- **Four themes, with Everforest first and the remaining three after the initial WATTS integration:** **Everforest → Solitude → Ethereal → Tokyo Night**. Source colours and assets must be verified against their official Omarchy theme repositories before implementation.
- **Preserve the engine:** Avoid changes to terminal emulation, PTY handling, bootstrap installation, packages, Android lifecycle, security or SSH protocol behaviour.
- **WATTS integration:** Native Android-compatible Python CLI first; local inference is optional, replaceable and started on demand. Keep model weights outside the APK. Do not assume desktop PyInstaller binaries run on Android. A missing model/runtime or unavailable remote host must not prevent normal terminal use.
- **Connectivity:** Local Android shell and standards-based SSH connections to Omarchy/Arch Linux and Windows (OpenSSH), including over Tailscale. This is not a claim of platform-specific adapters.
- **Performance:** Only consider functional cleanup after an upstream baseline and reproducible measurements. Never remove code merely because it is not Omarchy-specific; retain anything that protects compatibility or stability.

## Roadmap

The detailed milestone sequence, verification gates and non-goals live in **[ROADMAP.md](ROADMAP.md)**.

| Milestone | Purpose | Status |
| --- | --- | --- |
| OMA-001 | Reproducible unmodified upstream APK and test baseline | Owner-accepted emulator baseline; [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1) tagged |
| OMA-002 | Everforest visual foundation | Next — [#3](https://github.com/fsilverio-dev/omaterm/issues/3); implementation not yet verified |
| OMA-003 | WATTS, Terminal and SSH session launcher | Planned |
| OMA-004 | Android-compatible shared WATTS CLI | Planned |
| OMA-005 | On-demand local llama.cpp integration | Planned |
| OMA-006 | Shared instructions, knowledge and routing integration | Planned |
| OMA-007 | Mobile–desktop runtime connectivity | Planned |
| OMA-008 | Solitude, Ethereal, Tokyo Night | Planned |
| OMA-009 | Voice and hands-free interaction | Planned |
| OMA-010 | Evidence-based optimization and release preparation | Planned |

**Completed baseline:** [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) closed on 2026-12-29 after owner-confirmed emulator acceptance. Next is the native Android Everforest visual identity, without changing the terminal engine.

## Architecture and upstream compatibility

This repository is forked from `termux/termux-app`. The Android app/UI layer is the intended customization surface; `terminal-view`, `terminal-emulator`, `termux-shared`, native bootstrap handling and the [Termux package repositories](https://github.com/termux/termux-packages) should remain as close to upstream as possible.

For the initial visual fork, retain the `com.termux` application ID and existing bootstrap prefix `/data/data/com.termux/files/usr`. Termux packages are compiled against this prefix; renaming the package would require a separate packaging/bootstrap effort. **Keeping the package ID does not make a locally signed OmaTerm APK a drop-in update**: signing certificates and shared-user-ID plugin compatibility also matter. Never mix plugin APKs from incompatible signing sources.

OmaTerm builds and releases must disclose their relationship to upstream, preserve notices and GPL compliance, and must not use upstream's publicly shared test signing key for a trusted public distribution. Upstream's original repository documentation is archived here as **[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md)** for reference; the authoritative current documentation remains upstream.

## Build status

The intended upstream baseline is pinned at commit [`e61a5bec`](https://github.com/termux/termux-app/commit/e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d). On 2026-12-29, a local build from the `main` checkout reported `BUILD SUCCESSFUL` (1m 50s; 153 actionable tasks executed) with all four CPU architectures and a universal debug APK. The maintainer subsequently recorded the clean baseline checkout `261921ba8f7bcfa62e83c078e143c1fc98007c19`, now tagged [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1). See [baseline acceptance evidence](https://github.com/fsilverio-dev/omaterm/issues/1#issuecomment-8202333598). This is a source tag and local debug-build record, not a distributable release or a bit-for-bit reproducibility claim. Upstream's Gradle workflow uses Java 17 and builds debug APKs via:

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

### Emulator runtime acceptance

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

OmaTerm is a derivative of [Termux](https://github.com/termux/termux-app), principally licensed under **GPLv3-only**. Upstream contains component-specific licensing exceptions, including Apache-2.0 code and `termux-shared` exceptions. See [LICENSE.md](LICENSE.md) and [termux-shared/LICENSE.md](termux-shared/LICENSE.md).

The OmaTerm name and original project branding do not imply endorsement by Termux or Omarchy. Theme artwork and bundled fonts must be reviewed under their respective licenses before redistribution.
