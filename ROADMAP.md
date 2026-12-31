# OmaTerm roadmap

**Project:** [fsilverio-dev/omaterm](https://github.com/fsilverio-dev/omaterm)  
**Source:** [termux/termux-app](https://github.com/termux/termux-app)  
**Initial baseline:** `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**State:** Pre-alpha; [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) emulator baseline accepted; [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1) tagged. [OMA-002](https://github.com/fsilverio-dev/omaterm/issues/3) completed and published as [v0.1.0](https://github.com/fsilverio-dev/omaterm/tree/v0.1.0), a source-only development pre-release. [OMA-003](https://github.com/fsilverio-dev/omaterm/issues/5) is completed for v0.2.0. OMA-008A is completed for v0.3.0, a source-only pre-release that is merged and tagged. OMA-010A1, the signed release pipeline, OMA-010A2, the native updater, and OMA-010A3, private release distribution, are in progress for v0.4.0. Public APK distribution is deferred.

## Objective

Build the Android operating interface for W.A.T.T.S. using upstream Termux. WATTS CLI is the primary experience after installation/configuration; regular local terminal and SSH sessions remain available. The shared runtime agent, CLI, inference interface, knowledge, capability registry, approvals and execution remain in the [canonical WATTS repository](https://github.com/fsilverio-dev/watts). Desktop and mobile reuse that runtime; no duplicate agent or Core in OmaTerm. Support Android locally and SSH to Omarchy/Arch Linux and Windows/OpenSSH. Local model weights are separate from the APK; no mandatory cloud or inference dependency.

**Guiding rule:** *Upstream functionality; downstream aesthetics; evidence-based optimization.*

## Constraints and non-goals

1. **Visual-only first.** Never modify the PTY, emulator, shell, bootstrap or package repository implementation to implement a theme.
2. **Four official Omarchy themes:** **Everforest**, **Solitude**, **Ethereal** and **Tokyo Night**, with native theme support (OMA-008A). Verify upstream theme definitions, licenses and typography; do not approximate palettes or copy proprietary assets.
3. **Stability before size.** Leave generic standard protocol support and lifecycle handling intact even when not platform-specific. No unproven removal of adapters or dependencies.
4. **Package identity:** retain `com.termux` and its compiled `$PREFIX` for the prototype. This means an independently signed APK cannot be assumed to install alongside, or update, a pre-existing Termux APK.
5. **Trust and privacy:** no analytics, accounts or background services added. Preserve upstream permissions until separately audited.
6. **Maintenance:** track upstream and cherry-pick/merge security fixes after testing. Keep changes small and reviewable.

## Milestones

### OMA-001 — Establish upstream build baseline (v0.0.1) — completed on emulator

**Status:** Completed; owner-accepted on 2026-12-29. Windows SSH and physical-device compatibility remain unverified.

- Confirm pinned source, Java 17, Android SDK/NDK and Gradle prerequisites on Arch Linux.
- Produce an **unmodified** debug APK using the upstream-supported package variant.
- Record APK paths, SHA-256, size and reproducible build commands.
- Validate on a clean emulator or separate test device before risking an existing Termux installation.
- Verify first-launch bootstrap, `pkg update`, package installation, shell input, sessions, copy/paste and SSH.
- Test an SSH session to Omarchy and, where available, a Windows OpenSSH host.
- Record comparable startup, memory and responsiveness data; document known Android-version limitations.

**Acceptance:** Unmodified baseline APK works end to end; measurements recorded; no modifications to upstream runtime.

### OMA-002 — Everforest visual foundation (v0.1.0) — completed

**Status:** Completed, including the OMA-002D branding, OMA-002E welcome message and OMA-002F release adjustments.
[PR #4](https://github.com/fsilverio-dev/omaterm/pull/4) is merged and its four CI checks passed. v0.1.0 is published as a
source-only development pre-release, and an APK built from the tag was tested successfully on an emulator. The items in the
[validation record](#validation-record) marked as APK gates remain open, and must be closed before an APK is distributed.

- Verify the official Omarchy Everforest palette and license.
- Create original OmaTerm visual identity, app-level palette, dialogue/drawer/toolbar styling.
- Apply matching terminal ANSI palette using existing Termux support.
- Preserve configurable font/colors and existing session controls.
- Test text visibility, theme consistency, touch targets, keyboard handling and screen rotation.

**Acceptance:** Everforest is visually cohesive; all OMA-001 behaviours still pass.

### Responsibility boundary for WATTS milestones

**WATTS CLI remains responsible for AI inference, model management and agent orchestration.** OmaTerm only installs, launches, connects to and reports on it. OMA-003 and OMA-008A are implemented and accepted, OMA-010A1 to OMA-010A3 are in progress, and the rest of OMA-004 to OMA-010 is planned.

### OMA-003 — Session launcher (v0.2.0) — completed

**Status:** Implementation and owner acceptance are complete for [issue #5](https://github.com/fsilverio-dev/omaterm/issues/5),
including OMA-003B and OMA-003C. [PR #6](https://github.com/fsilverio-dev/omaterm/pull/6) is merged, see the [validation record](#validation-record).
v0.2.0 is a source-only development release, and the APK gates remain open. WATTS Cloud runs the CLI of a remote host over SSH, and
WATTS Local runs one on the device. See [docs/shortcut-bar.md](docs/shortcut-bar.md#watts) for the behaviour and settings.

**OMA-003B, settings interface:** the settings have the sections Terminal, WATTS, SSH and About, with icons that follow the
theme. The upstream donation link is in About.

**OMA-003C, launcher and SSH usability:** the default executable is `watts-cli` for WATTS Cloud and WATTS Local. The host
list shows connection details, and SSH and WATTS Cloud each remember their own host.

Later milestones add their own entry to the settings screen when they have something to configure: WATTS CLI updates
(OMA-004), performance (OMA-005) and voice (OMA-009). There are no placeholders for them until then. OMA-010A2 added
**Updates** for OmaTerm itself.

- Build on the shortcut bar to provide WATTS, Terminal and SSH launch options through existing session APIs; preserve ordinary shell access.
- Allow configuration of a local WATTS installation and remote host; if absent, explain and offer a normal shell.
- Add SSH profiles that build on `~/.ssh/config` rather than replacing it. Never store passwords or private keys in app preferences; preserve host key verification.
- Do not auto-install packages, start inference, or run an unconfirmed remote command.

**Acceptance:** Existing sessions are preserved; explicit launch choices and failure recovery work.

### OMA-004 — Android-compatible WATTS CLI

- Reuse the canonical WATTS Python runtime via Termux, initially without desktop-only packaged binaries.
- Validate dependencies, lifecycle, data path and interactive CLI functionality on emulator and then ARM64 hardware.
- Offer user-initiated installation, show the installed version, and check for and apply CLI updates only with user consent.
- Verify the source and integrity of downloads; keep a failed update recoverable. Preserve a user-configured `watts-cli-path`.

**Acceptance:** Shared CLI runs locally, or clearly reports unsupported features; no duplicated runtime. Installation, update and rollback do not affect existing sessions or user configuration.

### OMA-005 — Local inference

- Integrate the shared WATTS provider interface with an optional, separately installed local llama.cpp backend using an explicitly configured model and loopback endpoint.
- Keep GGUF outside APK, load on demand, expose status and stop/recovery options. Historical M51 results are recorded in [WATTS PR #67](https://github.com/fsilverio-dev/watts/pull/67); post-reboot server exit 139 remains unresolved.
- Add diagnostics for runtime availability, version and device compatibility, and reproducible benchmarks of throughput, memory, temperature and battery impact.

**Acceptance:** Recoverable start/stop and one valid local inference request; shell and SSH remain usable without inference; diagnostics and benchmark results are reproducible.

### OMA-006 — Knowledge-assisted routing

- Depend on WATTS-owned instructions, knowledge retrieval, typed capability proposals and deterministic validation; do not duplicate implementation.

**Acceptance:** Supported, ambiguous and unsupported requests are handled through shared runtime; no bypass of approval or policy.

### OMA-007 — Mobile–desktop connectivity

- Reuse the shared structured runtime transport when available; SSH remains the practical initial route.
- Start or resume the WATTS CLI on a remote host over standard SSH.
- Separate local and remote state and identify where a task will run.

**Acceptance:** Explicit host selection and recoverable connectivity; no silent fallback or credential duplication. Remote WATTS works with Omarchy/Arch Linux and, where available, Windows/OpenSSH.

### OMA-008 — Native themes (v0.3.0) — completed

**Status:** Implementation and owner acceptance of OMA-008A are complete, with all four themes instead of only Solitude as
planned before. [PR #7](https://github.com/fsilverio-dev/omaterm/pull/7) is merged and v0.3.0 is tagged. It is a source-only pre-release, and the APK gates remain
open. See the [validation record](#validation-record) for the results and the checks without one, and
[docs/themes.md](docs/themes.md) for the palettes, design, limitations and
[acceptance criteria](docs/themes.md#acceptance-criteria).

- One registry with stable IDs, a stored selection, and Everforest for unknown IDs.
- **Settings → Themes** with previews, Apply and Cancel, and a reset to Everforest.
- The terminal and interface change at runtime, and running sessions continue.
- `~/.termux/colors.properties` takes precedence for each colour, and is never written.
- Before an APK is distributed, research the origin and rights of the Solitude, Ethereal and Tokyo Night palettes.

**Acceptance:** Four persistent, selectable themes with no interruption of sessions or terminal regression.

### OMA-009 — Voice and hands-free interaction

- Add mobile voice input only after shared runtime integration is reliable; keep deliberate confirmation for consequential actions.

**Acceptance:** Optional voice input; manual typing and normal terminal functionality unaffected.

### OMA-010 — Optimization, update management and distribution review

**OMA-010A, signed APK releases and the native updater,** covers the independent signing key, and the update management and
the parts of the distribution review below that signed updates need:

- **OMA-010A1, signed release pipeline (v0.4.0) — in progress.** Independent signing that fails without a key, an increasing
  Android `versionCode`, release checks, a manifest for the updater, and a release workflow that needs an approval. See
  [docs/releasing.md](docs/releasing.md). A fresh installation of the signed APK is accepted. **Physical-device validation and
  the final distribution approval are pending.**
- **OMA-010A2, native updater (v0.4.0) — implemented, not accepted.** **Settings → Updates** finds, downloads and verifies a
  newer release, and hands it to the package installer of Android. Everything is started by the user. See
  [its behaviour and limitations](docs/releasing.md#native-updater). **A real signed update is pending.**
- **OMA-010A3, private release distribution (v0.4.0) — implemented, not accepted.** The updater uses a private HTTPS server that
  the user configures, or GitHub if it is selected, without a fallback. `distribution/release.py` prepares the files from signed
  APKs, also for only Android 7 or newer. See [private distribution](docs/releasing.md#private-distribution). OmaTerm is for
  personal use for now, so **public APK distribution is deferred**, and its gates remain open.

Optimization:

- Audit resources, code paths, optional integrations, SDK compatibility and dependencies. Categorize as: clearly unused; investigation needed; stability/security critical.
- Measure APK size, startup, RAM, input latency, battery and build complexity. Compare against OMA-001 and all four themes.
- Present potential removals with explicit benefit, risk and verification plan. Implement only independently reversible, measured improvements with no material regression.
- **No removal just to reduce line count.** Existing cross-platform behaviour remains unless verified irrelevant and safe.
- Define any hardware optimization profiles as opt-in, with a safe default for unknown devices.

Distribution review, required before publishing an APK or offering app updates:

- Decide whether distributing a `com.termux` fork is practical given signing and plugin constraints.
- Use an independently managed signing key for public builds; do not use upstream's publicly known test key.
- Preserve Termux GPL notices, license exceptions, security updates and package compatibility; check Omarchy theme/font licenses.
- Document backup, restore, APK source authenticity and update path.
- Test on supported Android versions and at least one physical device.
- If distribution risk remains high, publish theme/configuration assets rather than a misleading drop-in APK.

Update management:

- Check for OmaTerm releases, show release notes and hand over to the Android package installer only with user consent.
- Verify the authenticity of an update before offering to install it.

**Acceptance:** Demonstrated benefits and functional regression checks; a documented and tested installation/update/rollback and signing model, or an explicit decision not to publish an APK.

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
| Pull request and CI | OMA-002 | [#4](https://github.com/fsilverio-dev/omaterm/pull/4) merged, four CI checks passed |
| APK built from the v0.1.0 tag | OMA-002 | Tested successfully on an emulator. Not distributed |
| Owner acceptance | OMA-003 | Accepted on 2026-12-30, after regression tests and emulator validation |
| App unit tests | OMA-003 | All 113 passed for each of the debug and release variants on 2026-12-30, before the version was changed to 0.2.0 |
| App unit tests and debug build with version 0.2.0 | OMA-003 | No separate result recorded |
| SSH to a remote host over Tailscale, and the interactive WATTS CLI there | OMA-003 | Validated by the owner with WATTS v0.3.0.dev1 at commit `76b4953`, for which 481 WATTS regression tests passed |
| WATTS Cloud | OMA-003 | Accepted: connects to a ThinkPad with WATTS CLI v0.3.0.dev1 |
| Default executable | OMA-003C | Accepted: corrected to `watts-cli` |
| Saved WATTS and SSH hosts, remembered selections and long press | OMA-003C | Accepted |
| Settings icons and navigation | OMA-003B | Accepted |
| Checks not itemized in the acceptance: TalkBack, screens narrower than 360dp, WATTS Cloud connection errors, and WATTS Local with an installed CLI | OMA-003 | No separate result recorded. Not blocking the acceptance |
| Pull request | OMA-003 | [#6](https://github.com/fsilverio-dev/omaterm/pull/6) merged |
| Owner acceptance | OMA-008A | Accepted on 2026-12-30 |
| Settings regression tests | OMA-008A | Passed |
| Full Gradle regression suite | OMA-008A | Passed |
| Debug APK | OMA-008A | Built and installed successfully. Not distributed |
| Appearance of Solitude, Ethereal and Tokyo Night | OMA-008A | Validated visually with the WATTS Cloud interface |
| Session processes keep their PIDs after changing the theme: local shell, SSH and WATTS, visible and in the background | OMA-008A | No result recorded. Not blocking the acceptance |
| Accessibility: TalkBack and keyboard navigation | OMA-008A | No result recorded. Not blocking the acceptance |
| Themes on a physical device | OMA-008A | No result recorded. Not blocking the acceptance |
| Android 5 or 6, and `night-mode` set to `true` and `false` | OMA-008A | No result recorded. Not blocking the acceptance |
| Origin and rights of the Solitude, Ethereal and Tokyo Night palettes | OMA-008A | **Pending, APK gate**. The values are from Omarchy 4.6.3-1, see the [details](docs/themes.md#licence) |
| Pull request | OMA-008A | [#7](https://github.com/fsilverio-dev/omaterm/pull/7) merged, v0.3.0 tagged on the merge commit |
| Software keyboard on the Android emulator | OMA-002 | Not conclusive: deferred to the physical-device check |
| Keyboard on a physical device | OMA-002 | **Pending, APK gate** |
| Launcher icon, startup window, TV banner and About screen | OMA-002D | Open, APK gate: check on Android 7 or older, 8–11, and 12 or newer |
| Welcome message, existing installation | OMA-002E | Validated successfully |
| Welcome message, fresh installation | OMA-002E | **Pending, APK gate** |
| Header after `clear` | OMA-002F | Compact header validated visually. All 16 tests in `OmaTermShellIntegrationTest` passed |
| Full Gradle test suite | OMA-002 | Passed on 2026-12-30, including 66 app unit tests for each of the debug and release variants |
| Release and CI workflows | OMA-002F | Unsafe release workflows removed and branch filters updated, see [docs/versioning.md](docs/versioning.md#release-strategy) |
| Licence files | OMA-002 | GPLv3 text added as [COPYING](COPYING). Original MIT licences added for [Omarchy](docs/licenses/omarchy-MIT.txt) and [Everforest](docs/licenses/everforest-MIT.txt) |
| Everforest palette provenance | OMA-002 | Not known which Everforest file or version Omarchy's values were taken from, see the [details](docs/everforest-palette.md#licence) |
| Signed release pipeline | OMA-010A1 | Implemented. **Pending:** tests, CI, and a rehearsal with the real key |
| Independent signing key | OMA-010A1 | Created, and its certificate is pinned. **Pending, APK gate:** no result recorded for the backups and restoring one |
| Fresh installation of the signed v0.4.0 APK | OMA-010A1 | Accepted by the owner, recorded on 2026-12-30. The device was not recorded, so this does not close the physical-device gate |
| Signed release APK, reduced with R8, on a physical ARM64 device | OMA-010A1 | **Pending, APK gate** |
| Regression tests | OMA-010A1, OMA-010A2 | All passed, reported by the owner and recorded on 2026-12-31, before OMA-010A3 |
| Signed v0.4.0 APK with the updater | OMA-010A2 | Built and installed successfully, recorded on 2026-12-31. Built before OMA-010A3 |
| Updates page | OMA-010A2 | Validated visually by the owner, before the update source was added |
| Updates page on narrow and wide screens, with all themes, TalkBack and a keyboard | OMA-010A2, OMA-010A3 | **Pending**: no itemized result recorded |
| HTTPS connectivity to the private server over Tailscale | OMA-010A3 | Confirmed by the owner from a ThinkPad and a Samsung Galaxy M51, recorded on 2026-12-31 |
| Private distribution: release tooling and unit tests, lint, and debug and signed builds | OMA-010A3 | **Pending**: no result recorded yet |
| Private distribution: check, download and verification from the private server on a device | OMA-010A3 | **Pending** |
| Update from one signed release to the next with the native updater, keeping `$HOME`, `$PREFIX` and settings | OMA-010A2 | **Pending**: needs two signed builds with the updater and different version codes, see the [steps](docs/releasing.md#testing-the-updater) |
| Final distribution approval | OMA-010A1 | **Deferred, APK gate**: no public distribution for now |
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

### Release strategy for v0.1.0 to v0.3.0

All are development pre-releases with source only and no APKs, since debug builds use a public test key and there was no
independent signing key at that time. v0.1.0 is published, and v0.2.0 and v0.3.0 are tagged. v0.4.0 is planned as the first release
with signed APKs. See [docs/versioning.md](docs/versioning.md#release-strategy).

## Working model

- **`upstream` remote:** official Termux.
- **`origin/main`:** OmaTerm integration branch.
- **Feature branches:** one per OMA milestone or independently testable subtask.
- **Pull requests:** document scope, verification commands, screenshots for UI changes, risk and rollback.
- **Upstream attribution:** preserve [original Termux README](docs/UPSTREAM-README.md) and license files.

## Immediate next action

Review **OMA-010A1**, **OMA-010A2** and **OMA-010A3**, and get their GitHub CI checks to pass. The owner then prepares a
[private release](docs/releasing.md#private-distribution) and [tests a real update](docs/releasing.md#testing-the-updater).
Public distribution is deferred: close the APK gates before following the [release procedure](docs/releasing.md#release-procedure).
Do not install a custom APK over an existing Termux.

Next is **OMA-004**, the Android-compatible WATTS CLI. The milestone identifiers do not change, and are not the order of
implementation. The v0.0.1, v0.1.0, v0.2.0 and v0.3.0 tags remain immutable.
