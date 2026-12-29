# OmaTerm roadmap

**Project:** [fsilverio-dev/omaterm](https://github.com/fsilverio-dev/omaterm)  
**Source:** [termux/termux-app](https://github.com/termux/termux-app)  
**Initial baseline:** `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**State:** Pre-alpha; planning and repository setup only.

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

### OMA-003 — Reusable themes + Solitude (v0.2.0)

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

### OMA-006 — Optimization audit (v0.5.0)

- Inventory resources, code paths, optional integrations, SDK compatibility and dependencies.
- Categorize as: clearly unused; investigation needed; stability/security critical.
- Measure APK size, startup, RAM, input latency, battery and build complexity.
- Present potential removals with explicit benefit, risk and verification plan.
- **No removal just to reduce line count.** Existing cross-platform behaviour remains unless verified irrelevant and safe.

**Acceptance:** Evidence-backed removal candidates and baseline data, with no speculative runtime changes.

### OMA-007 — Approved optimizations (v0.6.0)

- Implement only changes whose value clearly exceeds compatibility and maintenance costs.
- Make each change independently reversible.
- Compare against OMA-001 and all four theme milestones.

**Acceptance:** No material reliability regression; measured benefit per accepted removal.

### OMA-008 — Distribution review (v1.0.0 candidate)

- Decide whether distributing a `com.termux` fork is practical given signing and plugin constraints.
- Document backup, restore, APK source authenticity and update path.
- Use an independently managed signing key for public builds; do not use upstream's publicly known test key.
- Preserve Termux GPL notices and license exceptions; check Omarchy theme/font licenses.
- Test on supported Android versions and at least one physical device.
- If distribution risk remains high, publish theme/configuration assets rather than a misleading drop-in APK.

**Acceptance:** Documented installation/rollback and security model, or an explicit decision not to publish an APK.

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

Complete **OMA-001** before editing any application UI or installing a custom APK over existing Termux.
