# OmaTerm roadmap

**Project:** [fsilverio-dev/omaterm](https://github.com/fsilverio-dev/omaterm)  
**Source:** [termux/termux-app](https://github.com/termux/termux-app)  
**Initial baseline:** `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**State:** Pre-alpha; OMA-001 completed. OMA-002 (v0.1.0, a source-only development pre-release) implementation and emulator validation complete; PR and CI validation pending.

## Objective

Produce a pleasant, fast, stable Android terminal with Omarchy-inspired native presentation, using upstream Termux as the runtime. Support Android locally and remote SSH workflows to **Omarchy/Arch Linux** and **Windows/OpenSSH**. Avoid unnecessary new infrastructure.

**Guiding rule:** *Upstream functionality; downstream aesthetics; evidence-based optimization.*

## Constraints and non-goals

1. **Visual-only first.** Never modify the PTY, emulator, shell, bootstrap or package repository implementation to implement a theme.
2. **Four official Omarchy themes:** implement **Everforest**, then **Solitude**, then **Ethereal**, then **Tokyo Night**. Verify upstream theme definitions, licenses and typography; do not approximate palettes or copy proprietary assets.
3. **Stability before size.** Leave generic standard protocol support and lifecycle handling intact even when not platform-specific. No unproven removal of adapters or dependencies.
4. **Package identity:** retain `com.termux` and its compiled `$PREFIX` for the prototype. This means an independently signed APK cannot be assumed to install alongside, or update, a pre-existing Termux APK.
5. **Trust and privacy:** no analytics, accounts or background services added. Preserve upstream permissions until separately audited.
6. **Maintenance:** track upstream and cherry-pick/merge security fixes after testing. Keep changes small and reviewable.

## Milestones

### OMA-001 — Establish upstream build baseline (v0.0.1)

**Status:** Completed.

- Confirm pinned source, Java 17, Android SDK/NDK and Gradle prerequisites on Arch Linux.
- Produce an **unmodified** debug APK using the upstream-supported package variant.
- Record APK paths, SHA-256, size and reproducible build commands.
- Validate on a clean emulator or separate test device before risking an existing Termux installation.
- Verify first-launch bootstrap, `pkg update`, package installation, shell input, sessions, copy/paste and SSH.
- Test an SSH session to Omarchy and, where available, a Windows OpenSSH host.
- Record comparable startup, memory and responsiveness data; document known Android-version limitations.

**Acceptance:** Unmodified baseline APK works end to end; measurements recorded; no modifications to upstream runtime.

### OMA-002 — Everforest visual foundation (v0.1.0)

**Status:** Implementation and emulator validation complete, including the OMA-002D branding, OMA-002E welcome message and
OMA-002F release adjustments. PR and CI validation are pending. v0.1.0 is a source-only development pre-release. The items in
the [validation record](#validation-record) marked as APK gates do not block it, but must be closed before an APK is
distributed.

- Verify the official Omarchy Everforest palette and license.
- Create original OmaTerm visual identity, app-level palette, dialogue/drawer/toolbar styling.
- Apply matching terminal ANSI palette using existing Termux support.
- Preserve configurable font/colors and existing session controls.
- Test text visibility, theme consistency, touch targets, keyboard handling and screen rotation.

**Acceptance:** Everforest is visually cohesive; all OMA-001 behaviours still pass.

### OMA-003 — Theme settings + Solitude (v0.2.0)

- Add a theme settings screen.
- Extract shared theme tokens so new themes do not require duplicate UI code.
- Verify official Omarchy Solitude values and distribution rights.
- Implement theme selection and persistence, including safe fallback.
- Confirm a theme change does not interrupt an active terminal session.

**Acceptance:** Everforest and Solitude switch reliably with no runtime regression.

### OMA-004 — Ethereal (v0.3.0)

- Verify official Omarchy Ethereal palette/asset licensing.
- Add to the existing theme system, with contrast/legibility checks.

**Acceptance:** All three themes pass the same visual and functional checks.

### OMA-005 — Tokyo Night (v0.4.0)

- Verify official Omarchy Tokyo Night palette/asset licensing.
- Add the fourth theme without changing the underlying system.
- Regression-test all four themes and default/fallback appearance.

**Acceptance:** Four selectable, persistent themes; no terminal or session regression.

### Responsibility boundary for OMA-006 to OMA-008

**WATTS CLI remains responsible for AI inference, model management and agent orchestration.** OmaTerm only installs, launches, connects to and reports on it. None of the milestones below are implemented yet.

### OMA-006 — Local WATTS installation and CLI updates (v0.5.0)

- Offer a user-initiated installation of the WATTS CLI in the local Termux environment.
- Show the installed version, and check for and apply CLI updates only with user consent.
- Verify the source and integrity of downloads; keep a failed update recoverable.
- Preserve a user-configured `watts-cli-path`.

**Acceptance:** Installation, update and rollback work without affecting existing sessions or user configuration.

### OMA-007 — Optional llama.cpp runtime support (v0.6.0)

- Support an optional, separately installed llama.cpp runtime for use by the WATTS CLI. OmaTerm does not run inference or manage models itself.
- Add diagnostics for runtime availability, version and device compatibility.
- Add reproducible performance benchmarking, including throughput, memory, temperature and battery impact.

**Acceptance:** OmaTerm works unchanged without the runtime; diagnostics and benchmark results are reproducible.

### OMA-008 — SSH profiles and remote WATTS (v0.7.0)

- Add SSH profiles that build on `~/.ssh/config` rather than replacing it.
- Start or resume the WATTS CLI on a remote host over standard SSH.
- Never store passwords or private keys in app preferences; preserve host key verification.

**Acceptance:** Profiles and remote WATTS work with Omarchy/Arch Linux and, where available, Windows/OpenSSH.

### OMA-009 — Hardware optimization profiles (v0.8.0)

- Define opt-in profiles for device classes, based on the audit below, with a safe default for unknown devices.
- Inventory resources, code paths, optional integrations, SDK compatibility and dependencies.
- Categorize as: clearly unused; investigation needed; stability/security critical.
- Measure APK size, startup, RAM, input latency, battery and build complexity.
- Present potential removals with explicit benefit, risk and verification plan.
- **No removal just to reduce line count.** Existing cross-platform behaviour remains unless verified irrelevant and safe.
- Implement only changes whose value clearly exceeds compatibility and maintenance costs.
- Make each change independently reversible.
- Compare against OMA-001 and all four theme milestones.

**Acceptance:** Evidence-backed profiles and removals with a measured benefit each, no speculative runtime changes and no material reliability regression.

### OMA-010 — OmaTerm update management (v1.0.0 candidate)

- Check for OmaTerm releases, show release notes and hand over to the Android package installer only with user consent.
- Verify the authenticity of an update before offering to install it.
- Complete the distribution review below first, since updates depend on a stable signing key and package identity.
- Decide whether distributing a `com.termux` fork is practical given signing and plugin constraints.
- Document backup, restore, APK source authenticity and update path.
- Use an independently managed signing key for public builds; do not use upstream's publicly known test key.
- Preserve Termux GPL notices and license exceptions; check Omarchy theme/font licenses.
- Test on supported Android versions and at least one physical device.
- If distribution risk remains high, publish theme/configuration assets rather than a misleading drop-in APK.

**Acceptance:** Documented and tested installation/update/rollback and security model, or an explicit decision not to publish an APK.

## Required verification matrix

| Test | Baseline | Every theme | Optimization |
| --- | --- | --- | --- |
| Android installation/bootstrap | Yes | Smoke | Yes |
| Shell and package manager | Yes | Smoke | Yes |
| SSH to Omarchy | Yes | Yes | Yes |
| SSH to Windows/OpenSSH | When available | Smoke | Yes |
| Input, Ctrl/Alt/Esc/arrows | Yes | Yes | Yes |
| Sessions, resume and rotation | Yes | Yes | Yes |
| Font and custom colors | Yes | Yes | Yes |
| APK size, cold start, memory | Record | Compare | Compare |
| Existing Termux migration/signature safety | Explicit warning | Verify | Verify |

## Validation record

| Item | Milestone | Result |
| --- | --- | --- |
| Upstream build baseline | OMA-001 | Completed |
| Extra keys: showing, hiding and the default-keys fallback | OMA-002 | Validated successfully |
| Debug APK | OMA-002 | Built and installed successfully |
| Pull request and CI | OMA-002 | **Pending, release gate** |
| Software keyboard on the Android emulator | OMA-002 | Not conclusive: deferred to the physical-device check |
| Keyboard on a physical device | OMA-002 | **Pending, APK gate** |
| Launcher icon, startup window, TV banner and About screen | OMA-002D | Open, APK gate: check on Android 7 or older, 8–11, and 12 or newer |
| Welcome message, existing installation | OMA-002E | Validated successfully |
| Welcome message, fresh installation | OMA-002E | **Pending, APK gate** |
| Header after `clear` | OMA-002F | Compact header validated visually. All 16 tests in `OmaTermShellIntegrationTest` passed |
| Full Gradle test suite | OMA-002 | Passed on 2026-12-30, including 66 app unit tests for each of the debug and release variants |
| Release and CI workflows | OMA-002F | Unsafe release workflows removed and branch filters updated, see [docs/versioning.md](docs/versioning.md#v010-release-strategy) |
| Licence files | OMA-002 | GPLv3 text added as [COPYING](COPYING). Original MIT licences added for [Omarchy](docs/licenses/omarchy-MIT.txt) and [Everforest](docs/licenses/everforest-MIT.txt) |
| Everforest palette provenance | OMA-002 | Not known which Everforest file or version Omarchy's values were taken from, see the [details](docs/everforest-palette.md#licence) |
| Independent APK signing and distribution | OMA-010 | **Pending, APK gate** |
| Startup, memory and APK size | OMA-002 | Recorded, not conclusive: see [docs/benchmark-v0.1.0.md](docs/benchmark-v0.1.0.md) |

It is not known whether the software keyboard behaviour is caused by OmaTerm or by the emulator. On a physical device,
check that the keyboard opens on tapping the terminal and from **More → Keyboard**, that the shortcut bar and extra keys
stay above it, and that it behaves the same after rotation and after returning to the app. Compare any failure with the
OMA-001 baseline.

### Welcome message (OMA-002E)

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the unmodified upstream login script runs it. This
replaces the earlier decision to keep the upstream message. It does not change `$PREFIX`, the bootstrap archives or the
login behaviour, and the file belongs to the user afterwards. See [docs/welcome-message.md](docs/welcome-message.md) for
customizing, disabling and restoring the upstream message.

### Header after `clear` (OMA-002F)

For interactive local Bash sessions, OmaTerm adds its own file to `$PREFIX/etc/profile.d`, which the upstream profile reads.
Package-owned files and user configuration are not changed. Other shells are not supported. See
[docs/welcome-message.md](docs/welcome-message.md#header-after-clear).

### Release strategy for v0.1.0

v0.1.0 is a development pre-release, published as source only, without APKs, since debug builds use a public test key and there is no independent
signing key yet. See [docs/versioning.md](docs/versioning.md#v010-release-strategy).

## Working model

- **`upstream` remote:** official Termux.
- **`origin/main`:** OmaTerm integration branch.
- **Feature branches:** one per OMA milestone or independently testable subtask.
- **Pull requests:** document scope, verification commands, screenshots for UI changes, risk and rollback.
- **Upstream attribution:** preserve [original Termux README](docs/UPSTREAM-README.md) and license files.

## Immediate next action

Open the OMA-002 pull request and complete its review and CI validation. Then publish v0.1.0 as a source-only development
pre-release. Close the APK gates in the [validation record](#validation-record) before
distributing an APK. Do not install a custom APK over an existing Termux.
