# OmaTerm roadmap

**Project:** [fsilverio-dev/omaterm](https://github.com/fsilverio-dev/omaterm)  
**Source:** [termux/termux-app](https://github.com/termux/termux-app)  
**Initial baseline:** `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**State:** Pre-alpha; [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) emulator baseline accepted; [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1) tagged. OMA-002 is next.

## Objective

Build the Android operating interface for W.A.T.T.S. using upstream Termux. WATTS CLI is the primary experience after installation/configuration; regular local terminal and SSH sessions remain available. The shared runtime agent, CLI, inference interface, knowledge, capability registry, approvals and execution remain in the [canonical WATTS repository](https://github.com/fsilverio-dev/watts). Desktop and mobile reuse that runtime; no duplicate agent or Core in OmaTerm. Support Android locally and SSH to Omarchy/Arch Linux and Windows/OpenSSH. Local model weights are separate from the APK; no mandatory cloud or inference dependency.

**Guiding rule:** *Upstream functionality; downstream aesthetics; evidence-based optimization.*

## Constraints and non-goals

1. **Visual-only first.** Never modify the PTY, emulator, shell, bootstrap or package repository implementation to implement a theme.
2. **Four official Omarchy themes:** implement **Everforest**, then, after initial WATTS integration, **Solitude**, **Ethereal**, and **Tokyo Night**. Verify upstream theme definitions, licenses and typography; do not approximate palettes or copy proprietary assets.
3. **Stability before size.** Leave generic standard protocol support and lifecycle handling intact even when not platform-specific. No unproven removal of adapters or dependencies.
4. **Package identity:** retain `com.termux` and its compiled `$PREFIX` for the prototype. This means an independently signed APK cannot be assumed to install alongside, or update, a pre-existing Termux APK.
5. **Trust and privacy:** no analytics, accounts or background services added. Preserve upstream permissions until separately audited.
6. **Maintenance:** track upstream and cherry-pick/merge security fixes after testing. Keep changes small and reviewable.

## Milestones

### OMA-001 — Establish upstream build baseline (v0.0.1) — completed on emulator

- Confirm pinned source, Java 17, Android SDK/NDK and Gradle prerequisites on Arch Linux.
- Produce an **unmodified** debug APK using the upstream-supported package variant.
- Record APK paths, SHA-256, size and reproducible build commands.
- Validate on a clean emulator or separate test device before risking an existing Termux installation.
- Verify first-launch bootstrap, `pkg update`, package installation, shell input, sessions, copy/paste and SSH.
- Test an SSH session to Omarchy and, where available, a Windows OpenSSH host.
- Record comparable startup, memory and responsiveness data; document known Android-version limitations.

**Acceptance:** Unmodified baseline APK works end to end; measurements recorded; no modifications to upstream runtime.

### OMA-002 — Everforest visual foundation (v0.1.0)

- Verify the official Omarchy Everforest palette and license.
- Create original OmaTerm visual identity, app-level palette, dialogue/drawer/toolbar styling.
- Apply matching terminal ANSI palette using existing Termux support.
- Preserve configurable font/colors and existing session controls.
- Test text visibility, theme consistency, touch targets, keyboard handling and screen rotation.

**Acceptance:** Everforest is visually cohesive; all OMA-001 behaviours still pass.

### OMA-003 — Session launcher
- Introduce WATTS, Terminal and SSH launch options through existing session APIs; preserve ordinary shell access.
- Allow configuration of a local WATTS installation and remote host; if absent, explain and offer a normal shell.
- Do not auto-install packages, start inference, or run an unconfirmed remote command.
**Acceptance:** Existing sessions are preserved; explicit launch choices and failure recovery work.

### OMA-004 — Android-compatible WATTS CLI
- Reuse the canonical WATTS Python runtime via Termux, initially without desktop-only packaged binaries.
- Validate dependencies, lifecycle, data path and interactive CLI functionality on emulator and then ARM64 hardware.
**Acceptance:** Shared CLI runs locally, or clearly reports unsupported features; no duplicated runtime.

### OMA-005 — Local inference
- Integrate the shared WATTS provider interface with a local llama.cpp backend using an explicitly configured model and loopback endpoint.
- Keep GGUF outside APK, load on demand, expose status and stop/recovery options. Historical M51 results are recorded in [WATTS PR #67](https://github.com/fsilverio-dev/watts/pull/67); post-reboot server exit 139 remains unresolved.
**Acceptance:** Recoverable start/stop and one valid local inference request; shell and SSH remain usable without inference.

### OMA-006 — Knowledge-assisted routing
- Depend on WATTS-owned instructions, knowledge retrieval, typed capability proposals and deterministic validation; do not duplicate implementation.
**Acceptance:** Supported, ambiguous and unsupported requests are handled through shared runtime; no bypass of approval or policy.

### OMA-007 — Mobile–desktop connectivity
- Reuse the shared structured runtime transport when available; SSH remains the practical initial route.
- Separate local and remote state and identify where a task will run.
**Acceptance:** Explicit host selection and recoverable connectivity; no silent fallback or credential duplication.

### OMA-008 — Remaining themes
- Extract reusable theme tokens if not already done. Add Solitude, Ethereal and Tokyo Night in that order, verifying palettes and rights.
**Acceptance:** Four persistent, selectable themes with no interruption of sessions.

### OMA-009 — Voice and hands-free interaction
- Add mobile voice input only after shared runtime integration is reliable; keep deliberate confirmation for consequential actions.
**Acceptance:** Optional voice input; manual typing and normal terminal functionality unaffected.

### OMA-010 — Optimization and distribution review
- Audit optional integrations, resources and dependencies; remove only independently reversible, measured improvements with no material regression.
- Preserve upstream licensing, security updates, signing and package compatibility; document backup/restore and test physical devices.
- Establish a distribution/signing decision before publishing an APK; avoid the upstream public test key for trusted builds.
**Acceptance:** Demonstrated benefits, functional regression checks, documented installation/rollback and signing model.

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

## Working model

- **`upstream` remote:** official Termux.
- **`origin/main`:** OmaTerm integration branch.
- **Feature branches:** one per OMA milestone or independently testable subtask.
- **Pull requests:** document scope, verification commands, screenshots for UI changes, risk and rollback.
- **Upstream attribution:** preserve [original Termux README](docs/UPSTREAM-README.md) and license files.

## Immediate next action

Complete **OMA-002** on the Everforest feature branch. Keep runtime changes out of the theme milestone. The remaining themes move after the initial WATTS Mobile integration; the baseline remains immutable.
