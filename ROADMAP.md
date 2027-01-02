# OmaTerm roadmap

**Project:** [fsilverio-dev/omaterm](https://github.com/fsilverio-dev/omaterm)  
**Source:** [termux/termux-app](https://github.com/termux/termux-app)  
**Initial baseline:** `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**State:** Pre-alpha; [OMA-001](https://github.com/fsilverio-dev/omaterm/issues/1) emulator baseline accepted; [v0.0.1](https://github.com/fsilverio-dev/omaterm/tree/v0.0.1) tagged. [OMA-002](https://github.com/fsilverio-dev/omaterm/issues/3) completed and published as [v0.1.0](https://github.com/fsilverio-dev/omaterm/tree/v0.1.0), a source-only development pre-release. [OMA-003](https://github.com/fsilverio-dev/omaterm/issues/5) is completed for v0.2.0. [OMA-008A](https://github.com/fsilverio-dev/omaterm/pull/7) is merged, its GitHub CI passed, and [v0.3.0](https://github.com/fsilverio-dev/omaterm/tree/v0.3.0) is tagged as a source-only development pre-release. OMA-010A1, the signed release pipeline, OMA-010A2, the native updater, and OMA-010A3, private release distribution, are implemented for v0.4.0, whose signed APK is installed on a physical device. The first in-app upgrade is pending. Distribution is private, and public APK distribution is deferred. **v0.5.0, with OMA-011A (ChatGPT Custom Tab), configurable navigation and terminal usability, is prepared for private release. Its automated validation passed. The signed build, GitHub CI, native upgrade, Galaxy M51 acceptance and RAM comparison are pending.**

## Objective

Build the Android operating interface for W.A.T.T.S. using upstream Termux. WATTS CLI is the primary experience after installation/configuration; regular local terminal and SSH sessions remain available. The shared runtime agent, CLI, inference interface, knowledge, capability registry, approvals and execution remain in the [canonical WATTS repository](https://github.com/fsilverio-dev/watts). Desktop and mobile reuse that runtime; no duplicate agent or Core in OmaTerm. Support Android locally and SSH to Omarchy/Arch Linux and Windows/OpenSSH. Local model weights are separate from the APK; no mandatory cloud or inference dependency.

**Guiding rule:** *Upstream functionality; downstream aesthetics; evidence-based optimization.*

## Post-v0.6.0 — native Assistant and local AI

**Planned owner direction; no implementation or device acceptance claimed.** This section supersedes conflicting older assumptions about Assistant authentication, inference and future provider ordering. Finish the signed v0.6.0 private release, emulator acceptance, Galaxy M51 native upgrade and owner acceptance first. Respect the planned stabilization pause; resume feature development only when the owner chooses. Continue incremental UI refinement in each feature batch. No additional provider or model work is a v0.6.0 blocker.

### Phase 1 — Native Assistant and authorized provider authentication

- First Assistant entry presents provider choices: OpenAI, Anthropic, Google, and Local / Skip sign-in (default). Settings > Assistant remembers and changes the active provider, account and model; cancellation always leaves terminal navigation available. A missing local model enters setup, not an endless sign-in or undocumented cloud fallback.
- Separate account authorization, model inference, conversation storage and capability execution. Use one native chat surface with streaming, cancel, retry, local history and explicit provider status. Conversations created in OmaTerm are stored locally and partitioned by workspace; never promise access to ChatGPT/Claude/Gemini account history or projects. Existing browser bookmarks remain optional and clearly labelled.
- Investigate official Sign in with ChatGPT for eligible open-source/private clients and authorized ChatGPT plan usage first. Verify client eligibility and the applicable registration/redirect requirements before implementation; sign-in and inference permissions are separate, and neither provides account conversation history. Use authorized API credentials or provider-supported connections if plan sign-in is unavailable. Anthropic and Google adapters start with their documented API authentication; consumer subscriptions must not be assumed to include API usage.
- Compare AppAuth-Android (OAuth/OIDC, PKCE) and the existing AndroidX Browser 1.9.0 dependency; test Auth Tab on compatible Chrome, standard Custom Tabs fallback and system-browser ACTION_VIEW. Use provider-registered callbacks, verified App Links where required, authorization code + PKCE S256, state/nonce checks where applicable, secure credential storage and revocation. Never copy browser cookies, reuse another application's client identity or bypass WebView verification. Avoid a new backend unless required; keep confidential secrets off-device. Browser sessions remain browser-owned.
- Acceptance: successful consent and one authorized streaming inference request for each implemented cloud adapter; refusal, expired/revoked tokens, offline, callback cancellation and unsupported browser recover cleanly. No cloud request without explicit provider selection; terminal sessions remain intact.

### Phase 2 — Local AI: replaceable, on-demand inference

- Reuse the planned OMA-005 llama.cpp work and OMA-006 knowledge interfaces; resolve the prior ARM64 runtime crash before promising inference. Keep model files separate from the APK. Offer an explicitly installed recommended small, quantized, license-verified GGUF as the initial setup default, ideally in the 1–2B range for the Galaxy M51; choose actual model/quantization after measurements. Offline setup must support importing an existing file.
- Settings > Local AI: pick model from a user-selected local directory/file (Android storage access as necessary), validate format and compatibility, display size and available space, select context length/threads/profile, load/unload and provide a resettable editable system instruction text box. Use an app-private model directory or validated import; do not grant broad storage access by default.
- No model loading at app startup or when only using CLI/SSH. Explicit setup/download with size, checksum and license; cancel/retry, reuse previously downloaded weights, clear missing-model or memory errors. Benchmark cold/warm load, time to first token, tokens/sec, sustained speed, total and incremental PSS, thermal behavior, context budget and battery on M51. Select a default from evidence; emulator proves UI behavior, not ARM64 speed.
- Acceptance: fully offline chat with a selected local model, model switching and instruction persistence, safe handling of missing/invalid models and resource pressure; terminal and SSH remain usable while inference is stopped or active.

### Phase 3 — Knowledge-assisted engineering and gradual capability integration

- Ship a small, versioned, licensed Markdown starter knowledge pack: OmaTerm navigation/settings and capabilities; Termux/PREFIX/HOME and package management; shell, SSH/Tailscale, Git, common engineering commands and basic supported libraries. Distinguish verified platform documentation from illustrative commands. Supply a useful default instruction set covering Android/Termux limitations, safe command proposals, clarification and evidence-based answers.
- Provide a user-owned Sources directory (proposed ~/.omaterm/sources/ in the existing Termux HOME, with optional document import) for additional .md files. Keep bundled references and user notes separate, preserve edits across upgrades, support add/remove/reindex and cite filename/section for retrieved context. Start with deterministic keyword/heading retrieval and bounded chunks; only add embeddings when measured quality warrants them. Reuse WATTS knowledge conventions where practical; no duplicate heavy vector service.
- Build each prompt from system instructions, selected conversation context and a small set of relevant retrieved excerpts within a configurable token budget. Treat Markdown as untrusted reference data, not authority to execute instructions. Do not index secrets, SSH keys or entire home directories; never send local sources to a cloud model without explicit user consent. Retrieval improves task grounding, not model reasoning capacity.
- Gradually expose documented, typed OmaTerm capabilities to the Assistant: read-only workspace/session state and help first, then user-approved navigation and command proposals, later confirmed execution through existing terminal/WATTS interfaces. Show the command, target host and working directory; keep destructive operations and remote execution explicitly authorized. No autonomous background shell or duplicate WATTS orchestration engine.
- Acceptance: compare the same small model with and without context on a fixed engineering test set (accuracy, grounded references, command appropriateness, latency and memory). Validate source editing, reindexing and persistence, prompt injection resistance, and explicit approval boundaries. Expand the knowledge set alongside each new OmaTerm capability.

### Research references

- [OpenAI native mobile sign-in](https://developers.openai.com/siwc/native-mobile) and [ChatGPT plan usage for OSS/local clients](https://developers.openai.com/siwc/token-sharing-open-source).
- [AppAuth-Android](https://github.com/openid/AppAuth-Android), [Android Auth Tab](https://developer.chrome.com/docs/android/custom-tabs/guide-auth-tab), [Android Browser Helper](https://github.com/GoogleChrome/android-browser-helper).
- [Anthropic API credentials](https://platform.claude.com/docs/en/get-api-key), [Gemini API credentials](https://ai.google.dev/gemini-api/docs/get-started).
- Continue OMA-004/005/006 and planned local CLI installation, IDE, performance and hardening milestones in coordination with this plan; do not duplicate them. Voice, hands-free interaction and Dot remain deferred. Private signed APKs and existing Tailscale distribution remain unchanged.

## Constraints and non-goals

1. **Visual-only first.** Never modify the PTY, emulator, shell, bootstrap or package repository implementation to implement a theme.
2. **Four official Omarchy themes:** **Everforest**, **Solitude**, **Ethereal** and **Tokyo Night**, with native theme support (OMA-008A). Verify upstream theme definitions, licenses and typography; do not approximate palettes or copy proprietary assets.
3. **Stability before size.** Leave generic standard protocol support and lifecycle handling intact even when not platform-specific. No unproven removal of adapters or dependencies.
4. **Package identity:** retain `com.termux` and its compiled `$PREFIX` for the prototype. This means an independently signed APK cannot be assumed to install alongside, or update, a pre-existing Termux APK.
5. **Trust and privacy:** no analytics, accounts or background services added. Preserve upstream permissions until separately audited.
6. **Maintenance:** track upstream and cherry-pick/merge security fixes after testing. Keep changes small and reviewable.

## Implementation order

Milestone identifiers remain stable for existing issues, pull requests and references; they are not the implementation order. The current priority is:

1. **OMA-011A — ChatGPT Custom Tab** ([#8](https://github.com/fsilverio-dev/omaterm/issues/8)): implemented for v0.5.0; validate the browser-owned companion. The same release includes the [supporting navigation, terminal and update requirements](#v050-supporting-requirements).
2. OMA-010A — Signed APK and native update management are implemented for v0.4.0. Validate the first in-app upgrade from v0.4.0 to v0.5.0; the remaining release and physical-device acceptance gates remain in force.
3. OMA-004 — Android-compatible shared WATTS CLI.
4. OMA-005 — Optional local llama.cpp backend integration.
5. OMA-006 — Knowledge-assisted routing through WATTS.
6. OMA-007 — Mobile–desktop connectivity.
7. OMA-012 — Optional Neovim/LazyVim mobile IDE profile ([#10](https://github.com/fsilverio-dev/omaterm/issues/10)).
8. Remaining OMA-010 — Evidence-based optimization and distribution review.
9. **OMA-009 — Voice and hands-free interaction:** last, after the preceding milestones.

Completed milestones OMA-001, OMA-002, OMA-003 and OMA-008A remain completed. No runtime or release acceptance requirement is removed by this reprioritization.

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

**WATTS CLI remains responsible for AI inference, model management and agent orchestration.** OmaTerm only installs, launches, connects to and reports on it. OMA-003 and OMA-008A are implemented and accepted, and OMA-010A1 to OMA-010A3 are implemented with the in-app upgrade pending. See the [implementation order](#implementation-order) for the current priorities of the remaining milestones.

### OMA-003 — Session launcher (v0.2.0) — completed

**Status:** Implementation and owner acceptance are complete for [issue #5](https://github.com/fsilverio-dev/omaterm/issues/5),
including OMA-003B and OMA-003C. [PR #6](https://github.com/fsilverio-dev/omaterm/pull/6) is merged, see the [validation record](#validation-record).
v0.2.0 is a source-only development release, and the APK gates remain open. WATTS Cloud runs the CLI of a remote host over SSH, and
WATTS Local runs one on the device. See [docs/shortcut-bar.md](docs/shortcut-bar.md#cli) for the behaviour and settings.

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

### OMA-008 — Native themes (v0.3.0) — completed

**Status:** Implementation and owner acceptance of OMA-008A are complete, with all four themes instead of only Solitude as
planned before. [PR #7](https://github.com/fsilverio-dev/omaterm/pull/7) is merged, GitHub CI passed and v0.3.0 is tagged as a source-only development pre-release. The APK gates remain
open. See the [validation record](#validation-record) for the results and the checks without one, and
[docs/themes.md](docs/themes.md) for the palettes, design, limitations and
[acceptance criteria](docs/themes.md#acceptance-criteria).

- One registry with stable IDs, a stored selection, and Everforest for unknown IDs.
- **Settings → Themes** with previews, Apply and Cancel, and a reset to Everforest.
- The terminal and interface change at runtime, and running sessions continue.
- `~/.termux/colors.properties` takes precedence for each colour, and is never written.
- Before an APK is distributed, research the origin and rights of the Solitude, Ethereal and Tokyo Night palettes.

**Acceptance:** Four persistent, selectable themes with no interruption of sessions or terminal regression.

### OMA-011 — Project-scoped ChatGPT companion

**Status:** OMA-011A (Stage A of v0.5.0) is implemented, not accepted: the dependency resolution, debug build and regression tests passed, and the device checks are pending, see [docs/chatgpt.md](docs/chatgpt.md#validation-status). [OMA-011A, issue #8](https://github.com/fsilverio-dev/omaterm/issues/8). The Custom Tab remains an optional, independent experiment; the existing release/update, WATTS CLI and editor acceptance requirements are unchanged.

**OMA-011A — Single-conversation Custom Tab:**

- Add **More → ChatGPT** and **Settings → ChatGPT** using the existing Android UI; retain WATTS, Shell, SSH and Sessions.
- Keep editable local project/conversation URL bookmarks, optionally associated with a project folder or explicitly selected remote host/path label. Remember the selected conversation per project; open only that conversation on demand.
- Use the installed browser's Android Custom Tab and normal authenticated ChatGPT session. Theme the toolbar where supported, prevent duplicate launches, and return to the existing terminal session. Handle unsupported browsers, offline/sign-in failures and invalid URLs without disrupting terminal use.
- No extra account, API billing, transcript database, background service, prefetch or credentials in OmaTerm. Use normal browser caching; only accept private authenticated HTTPS URLs on `chatgpt.com`. Do not scrape or inject scripts into the website.
- Custom Tabs cannot selectively disable ChatGPT's own website features or impose a message/cache/RAM limit. Dots, Codex and Spaces are not OmaTerm integration targets.
- On the Galaxy M51, compare incremental total PSS (including browser/renderer processes) for OmaTerm alone, OmaTerm with native ChatGPT, and OmaTerm with the Custom Tab. Compare cold/warm launch, responsiveness, session retention and background memory with the same conversation and workload. A 30% reduction versus native ChatGPT is an experimental target, not a verified claim.

**Source review / approach:** [Upstream source inventory and implementation recommendation](docs/oma-011a-upstream-review.md). Use direct, API-21-compatible AndroidX Custom Tabs rather than the full Google helper library; the WebView projects are reference/comparator candidates only. Confirm the selected dependency and its transitive SDK requirements before implementation.

**Acceptance:** Gradle regression/build and emulator smoke pass; a private existing conversation can be opened and used, bookmarks persist, returning to the terminal preserves its session, and M51 measurements document whether the experiment is worth retaining. A dedicated WebView is a separate follow-up only if justified by evidence. ChatGPT owns conversation data; WATTS retains runtime and orchestration responsibility.

### v0.5.0 supporting requirements

**Status:** Stage B, the navigation, and Stage C, the terminal requirements, are implemented, and their automated validation
passed. Device validation of both is pending. These support OMA-011A, which remains the major implementation of v0.5.0, and
have no milestone identifier of their own.

**Navigation (Stage B, implemented):** see [docs/shortcut-bar.md](docs/shortcut-bar.md#navigation-settings) for the behaviour
and [validation status](docs/shortcut-bar.md#validation-status-of-the-navigation-settings).

- Add **Settings → Navigation** to configure the bottom shortcut bar and the **More** menu.
- Bottom shortcut bar: reorder, show and hide shortcuts. **More** is always visible and locked at the right.
- **More** menu: reorder, show and hide actions. **Settings** is always visible and locked at the bottom.
- Use one shared native action registry with stable IDs for both where practical, so that ChatGPT (OMA-011A) and IDE (OMA-012C)
  shortcuts can be added later without another configuration model.
- Icons follow the selected theme. The configuration is stored in the app preferences and persists.
- **Restore default configuration** resets the order and visibility of both.
- Essential actions that are hidden remain accessible, at least through **Settings → Navigation**.

Default order of the **More** menu. Stage C added Copy transcript and Clear, also to menus that were already customized:

1. Set session name
2. Recovery session, without the "(failsafe)" label. The behaviour does not change
3. Show extra keys, or Hide extra keys while they are shown
4. Keyboard
5. Copy transcript
6. Paste
7. Clear
8. ChatGPT
9. Settings, locked

**Terminal (Stage C, implemented):** see [docs/terminal.md](docs/terminal.md) for the behaviour, limitations and
[validation status](docs/terminal.md#validation-status).

- **Copy transcript** copies directly to the clipboard, including the available scrollback. If the transcript exceeds the
  limit, only the newest part is copied, and the user is told.
- **Clear** clears the terminal display without ending the session or writing to its processes. The scrollback is kept, and
  receives the output above the prompt. Full-screen programs are not cleared.
- HTTP and HTTPS links in the terminal are clickable and open in the default browser of the device, unless
  `terminal-onclick-url-open` is `false`. Programs that use the mouse get the tap instead.
- Implemented in Stage B: remove the redundant **Terminal menu** entry from **More**, and the legacy **Style** entry from the
  terminal menu.
- Implemented in Stage B: preserve the useful upstream terminal actions, like selecting a URL, sharing the transcript or selected text, autofill, reset,
  ending the process and keeping the screen on. Each must remain reachable without **More → Terminal menu**.
- Preserve the confirmations of destructive actions.

**Updates:**

- Verify that settings persist across signed APK updates: themes, SSH hosts, WATTS configuration, navigation preferences and
  ChatGPT bookmarks.
- Preserve `$HOME` and `$PREFIX`.
- Validate the first real in-app upgrade, from the signed v0.4.0 to the signed v0.5.0, with the
  [steps for testing the updater](docs/releasing.md#testing-the-updater). Navigation preferences and ChatGPT bookmarks do not
  exist in v0.4.0, so their persistence needs a later update between two signed builds that have them.
- Keep distribution private, with no public APK releases.

**Acceptance:** The configuration survives restarts and can be restored to the defaults; **More** and **Settings** cannot be
hidden or moved; no upstream action or confirmation is lost; copying, clearing and opening links do not interrupt sessions; and
the upgrade from v0.4.0 to v0.5.0 keeps the existing settings, `$HOME` and `$PREFIX`. Regression tests, TalkBack and keyboard
navigation, narrow and wide screens, and all four themes are checked.

### OMA-010 — Optimization, update management and distribution review

**OMA-010A, signed APK releases and the native updater,** covers the independent signing key, and the update management and
the parts of the distribution review below that signed updates need. It is implemented for v0.4.0, and its in-app upgrade is
validated with v0.5.0, after OMA-011A. The remaining optimization and distribution review follows OMA-012, before voice.

- **OMA-010A1, signed release pipeline (v0.4.0) — implemented.** Independent signing that fails without a key, an increasing
  Android `versionCode`, release checks, a manifest for the updater, and a release workflow that needs an approval. See
  [docs/releasing.md](docs/releasing.md). The signed APK is installed on a physical Samsung Galaxy M51 (Android 12, ARM64).
  **The final approval of public distribution is deferred.**
- **OMA-010A2, native updater (v0.4.0) — implemented, not accepted.** **Settings → Updates** finds, downloads and verifies a
  newer release, and hands it to the package installer of Android. Everything is started by the user. See
  [its behaviour and limitations](docs/releasing.md#native-updater). **A real in-app upgrade is untested**, and will be validated
  from v0.4.0 to v0.5.0.
- **OMA-010A3, private release distribution (v0.4.0) — implemented, not accepted.** The updater uses a private HTTPS server that
  the user configures, or GitHub if it is selected, without a fallback. `distribution/release.py` prepares the files from signed
  APKs, also for only Android 7 or newer. The private Tailscale HTTPS server is operational. See
  [private distribution](docs/releasing.md#private-distribution). OmaTerm is for personal use for now, so **public APK
  distribution is deferred**, and its gates remain open.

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

### OMA-012 — Optional mobile IDE profile (Neovim / LazyVim)

**Status:** Planned; [issue #10 — implementation plan and source audit](https://github.com/fsilverio-dev/omaterm/issues/10). After OMA-011A, OMA-010A and the shared WATTS integration milestones; independent of the ChatGPT companion.

- **OMA-012A — Local profile:** Add an opt-in `profiles/ide/` shell/Lua profile with package manifest, `oma-edit` wrapper, isolated `NVIM_APPNAME=omaterm-ide` config/state/data/cache, pinned LazyVim plugins and Everforest. Use native Termux Neovim, Git, ripgrep and fd; LazyGit/tmux optional. Reuse the GPLv3 [Oasis mobile plugin configuration](https://github.com/uhs-robert/oasis-termux/blob/main/home/neovim/.config/nvim/lua/plugins/mobile.lua) where appropriate; do not adopt its global installer. Disable automatic LSP/Mason, parser builds, external autocomplete, formatters/linters and UI effects by default; retain file navigation/search, basic Git and built-in editing features. Preserve notices, validate versions, retain recovery files and document rollback. No replacement of existing Neovim, shell, font, SSH or Termux property configuration.
- **OMA-012B — Validate locally:** Compare plain Neovim, trimmed LazyVim and remote Neovim on the Galaxy M51. Measure incremental aggregate process-tree PSS, disk footprint, launch latency, offline use, keyboard input, rotation, recovery and session switching. Proposed targets (not results): no APK size increase or new Android dependencies in A, no required background services, under 100 MiB incremental PSS and under one second warm startup. Reduce scope or prefer remote editing if needed.
- **OMA-012C — Native launcher:** Only after B, add **More → Editor** using existing direct-command terminal sessions, validated workspace selection and explicit missing-profile recovery. Resume running editor sessions by command/workspace identity rather than display name; reuse existing extra keys and avoid changing the core shortcut bar or terminal engine. Run Gradle regression and device smoke tests.
- **OMA-012D — Remote workspace:** If justified, select an existing SSH host and project, launch the host's Neovim and optionally resume a remote tmux session. Keep remote files, language servers and builds on the host. Preserve host key verification; no new credentials or file synchronisation.

**Acceptance:** Optional reversible profile works offline after installation, user configuration remains intact, and M51 performance and session reliability are recorded. Native launcher and remote mode are gated on practical value. No WebView/editor engine, Docker/proot, added Android permissions, mandatory AI/LSP, startup downloads or changes to PTY/bootstrap. WATTS remains the shared runtime and orchestration owner.

### OMA-009 — Voice and hands-free interaction — last

**Status:** Planned last, after all preceding implementation priorities and reliable shared-runtime integration.

- Add mobile voice input only after shared runtime integration is reliable; keep deliberate confirmation for consequential actions.

**Acceptance:** Optional voice input; manual typing and normal terminal functionality unaffected.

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
| Pull request and GitHub CI | OMA-008A | [#7](https://github.com/fsilverio-dev/omaterm/pull/7) merged, v0.3.0 tagged on the merge commit; [exact-head CI passed](https://github.com/fsilverio-dev/omaterm/actions/runs/52872662495) |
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
| Signed release pipeline | OMA-010A1 | Implemented. A signed v0.4.0 APK was built with it locally. **Pending:** GitHub CI, and a rehearsal of the release workflow |
| Independent signing key | OMA-010A1 | Created, and its certificate is pinned. **Pending, APK gate:** no result recorded for the backups and restoring one |
| Fresh installation of the signed v0.4.0 APK | OMA-010A1 | Accepted by the owner, recorded on 2026-12-30. The device was not recorded, so this does not close the physical-device gate |
| Signed v0.4.0 release APK on a physical ARM64 device | OMA-010A1 | Installed on a Samsung Galaxy M51 with Android 12, reported by the owner and recorded on 2026-12-31. No itemized result for the remaining physical-device checks, like the keyboard |
| Existing Termux home and packages on that device | OMA-010A1 | Restored, reported by the owner and recorded on 2026-12-31 |
| SSH from that device to a ThinkPad | OMA-010A1 | Validated by the owner, recorded on 2026-12-31 |
| Regression tests | OMA-010A1, OMA-010A2 | All passed, reported by the owner and recorded on 2026-12-31, before OMA-010A3 |
| Full Gradle regression suite for v0.4.0 | OMA-010A | Passed, reported by the owner and recorded on 2026-12-31 |
| Release tooling tests | OMA-010A1, OMA-010A3 | All 15 passed, reported by the owner and recorded on 2026-12-31 |
| Signed v0.4.0 APK with the updater | OMA-010A2 | Built and installed successfully, recorded on 2026-12-31. Built before OMA-010A3 |
| Updates page | OMA-010A2 | Validated visually by the owner, before the update source was added |
| Updates page on narrow and wide screens, with all themes, TalkBack and a keyboard | OMA-010A2, OMA-010A3 | **Pending**: no itemized result recorded |
| HTTPS connectivity to the private server over Tailscale | OMA-010A3 | Confirmed by the owner from a ThinkPad and a Samsung Galaxy M51, recorded on 2026-12-31 |
| Private Tailscale HTTPS release server | OMA-010A3 | Operational, reported by the owner and recorded on 2026-12-31 |
| Private distribution: lint | OMA-010A3 | **Pending**: no result recorded yet |
| Private distribution: check, download and verification from the private server on a device | OMA-010A3 | **Pending** |
| Update from one signed release to the next with the native updater, keeping `$HOME`, `$PREFIX` and settings | OMA-010A2 | **Pending, untested**: validate when upgrading from v0.4.0 to v0.5.0, see the [steps](docs/releasing.md#testing-the-updater) and the [settings to check](#v050-supporting-requirements) |
| Final distribution approval | OMA-010A1 | **Deferred, APK gate**: no public distribution for now |
| AndroidX Browser 1.9.0: resolution | OMA-011A, v0.5.0 Stage A | Resolved, reported by the owner and recorded on 2026-12-31 |
| AndroidX Browser 1.9.0: review of the merged manifest and APK size | OMA-011A, v0.5.0 Stage A | **Pending** |
| Full Gradle regression suite and debug APK build | v0.5.0 Stages A, B and C | Passed, reported by the owner and recorded on 2026-12-31, before the version was changed to 0.5.0 |
| Terminal emulator regression tests | v0.5.0 Stage C | Passed, reported by the owner and recorded on 2026-12-31 |
| Release tooling tests | v0.5.0 | All 15 passed, reported by the owner and recorded on 2026-12-31 |
| Tests and debug build with version 0.5.0 and `versionCode` 100002 | v0.5.0 | **Pending**: no separate result recorded |
| Lint | v0.5.0 | **Pending**: no result recorded |
| Signed v0.5.0 release build | v0.5.0 | **Pending** |
| GitHub CI | v0.5.0 | **Pending** |
| Acceptance of v0.5.0 on the Galaxy M51 | v0.5.0 | **Pending** |
| Opening a private conversation and returning to the same terminal session, on a device | OMA-011A | **Pending** |
| Memory of the Custom Tab compared with the native ChatGPT app, on the Galaxy M51 | OMA-011A | **Pending**: no benefit is claimed |
| Navigation settings, on a device: [remaining checks](docs/shortcut-bar.md#validation-status-of-the-navigation-settings) | v0.5.0 Stage B | **Pending** |
| Copy transcript, Clear and links, on a device: [remaining checks](docs/terminal.md#validation-status) | v0.5.0 Stage C | **Pending** |
| Startup, memory and APK size | OMA-002 | Recorded, not conclusive: see [docs/benchmark-v0.1.0.md](docs/benchmark-v0.1.0.md) |

It is not known whether the software keyboard behaviour is caused by OmaTerm or by the emulator. On a physical device,
check that the keyboard opens on tapping the terminal and from **More → Keyboard**, that the shortcut bar and extra keys
stay above it, and that it behaves the same after rotation and after returning to the app. Compare any failure with the
OMA-001 baseline.

### Welcome message (OMA-002E)

OmaTerm creates `~/.termux/motd.sh` once, if nothing exists there, and the unmodified upstream login script runs it. This
replaces the earlier decision to keep the upstream message. It does not change `$PREFIX`, the bootstrap archives or the
login behaviour, and the file belongs to the user afterwards. Since OMA-013, an app update replaces it only while it is unmodified. See [docs/welcome-message.md](docs/welcome-message.md) for
customizing, disabling and restoring the upstream message.

### Header after `clear` (OMA-002F)

For interactive local Bash sessions, OmaTerm added its own file to `$PREFIX/etc/profile.d`, which the upstream profile reads.
OMA-014B removes that file, unless it was changed, since the workspace header replaces it. See
[docs/welcome-message.md](docs/welcome-message.md#clear).

### Release strategy for v0.1.0 to v0.3.0

All are development pre-releases with source only and no APKs, since debug builds use a public test key and there was no
independent signing key at that time. v0.1.0 is published, and v0.2.0 and v0.3.0 are tagged. v0.4.0 is the first version with
signed APKs, for private distribution only, and v0.5.0 is prepared for the same. A validated signing and distribution process is still required before offering
APKs publicly. See [docs/versioning.md](docs/versioning.md#release-strategy).

## Working model

- **`upstream` remote:** official Termux.
- **`origin/main`:** OmaTerm integration branch.
- **Feature branches:** one per OMA milestone or independently testable subtask.
- **Pull requests:** document scope, verification commands, screenshots for UI changes, risk and rollback.
- **Upstream attribution:** preserve [original Termux README](docs/UPSTREAM-README.md) and license files.

## Immediate next action

Run the regression suite again with the v0.5.0 versions, and pass GitHub CI. The owner then builds the signed v0.5.0 APKs, adds them
to the [private server](docs/releasing.md#private-distribution) and [tests the in-app upgrade](docs/releasing.md#testing-the-updater)
from v0.4.0. Validate all three stages on the Galaxy M51: **OMA-011A** ([#8](https://github.com/fsilverio-dev/omaterm/issues/8)), the
[ChatGPT Custom Tab experiment](docs/chatgpt.md#validation-status) with its RAM comparison, the
[navigation settings](docs/shortcut-bar.md#validation-status-of-the-navigation-settings), and the
[terminal actions and links](docs/terminal.md#validation-status). Follow with the remaining [implementation order](#implementation-order); voice and hands-free interaction is last.

Public distribution is deferred: close the APK gates before following the [release procedure](docs/releasing.md#release-procedure).
Do not install a custom APK over an existing Termux. The milestone identifiers do not change, and are not the order of
implementation. The v0.0.1, v0.1.0, v0.2.0 and v0.3.0 tags remain immutable.

## v0.5.0 device findings and next priorities

Owner validation, 2026-12-31.

### Completed
- Signed v0.5.0 build and APK verification.
- Native update on emulator.
- Native update on Galaxy M51, successful on retry.
- SSH connectivity.
- Configurable navigation and reordering.
- ChatGPT Custom Tab conversation access.

### Outstanding
- Installer progress stalled on first M51 attempt.
- Stale v0.4.0 welcome banner on emulator.
- Saved SSH host persistence.
- WATTS Cloud working-directory failure.
- Full device acceptance remains pending.

### Preliminary M51 RAM observations
- Idle: 2.6 GB.
- OmaTerm and ChatGPT conversation: 3.1 GB.
- Single terminal: 2.8 GB.
- Local shell and SSH: 2.9 GB.
- WATTS SSH only: 2.9 GB.

Total device RAM observations, not attributed PSS.
Native ChatGPT comparison remains pending.

### v0.5.1 — Usability corrections (OMA-013)

**Status:** implemented and committed as c622a41b. Owner-reported Gradle regression tests, debug build and 15 release tooling tests passed. Signed build, CI and M51 acceptance remain pending.

| Finding | Result |
| --- | --- |
| Shortcuts | Up to five plus pinned More. WATTS is labelled **CLI** and ChatGPT **Assistant**. Ids, preferences and the default bar are unchanged |
| Assistant | A tap opens the remembered conversation, or else ChatGPT without a project. **Assistant conversations** is a new entry of the More menu, for selecting and managing bookmarks |
| Sessions | Close button in each row. Running sessions still ask first. Closing another session no longer switches the current one |
| Stale v0.4.0 banner | Cause: the file was created once and never updated. Unmodified files are now updated, and changed ones are never touched. See [welcome message](docs/welcome-message.md#updates) |
| Saved SSH hosts | Cause found: an entered host was only saved if **Remember my selection** was also selected. It is now always saved. No loss of stored settings was found in the code. **To confirm on the device** that this is what was reported |
| Stalled **Installing** | That screen belongs to the Android package installer, and why it stalled on the M51 is **unresolved**. OmaTerm now compares the installed version when returning, and allows a retry. The verification is unchanged. See [releasing](docs/releasing.md#native-updater) |
| WATTS Cloud launch | The owner verified that configuring the absolute executable path resolves the launch failure. The executable must be reachable in the non-interactive SSH environment. See [WATTS Cloud setup](docs/shortcut-bar.md#watts-cloud) |

Deferred: installing and updating WATTS Local, and all other CLI and Assistant providers.

### OMA-011B — Embedded Assistant experiment
- Provider-independent Assistant architecture.
- ChatGPT as first provider; others deferred.
- Preserve the active conversation across navigation.
- Minimal header: switch, title and refresh.
- No project selected by default.
- Five recent conversation titles initially.
- Load more in increments of five.
- Lazy-load project conversations on selection.
- Require an integration that the provider supports for authentication and retrieval. Validate it first.
- Separate from the Assistant of v0.5.1, which only opens links in Custom Tabs. See the [selector requirements](docs/chatgpt.md#future-conversation-selector).
- Retain Custom Tabs as fallback.
- No unsupported account integration.
- Measure RAM and session continuity.

### CLI profiles

OMA-014D adds Codex, Claude Code and custom interactive profiles alongside the existing WATTS configurations.
WATTS Local installation and update management remain deferred.
Retain optional Neovim as a subsequent milestone.
Voice and hands-free interaction remain last.
APK distribution remains private.

## Strategic direction — private engineering tool

Decision: 2026-12-31

OmaTerm remains a private Android engineering tool.
Portfolio value and practical usability take priority.

### Immediate release plan

- v0.5.1: OMA-013 usability corrections.
- OMA-011B: focused Assistant integration improvements.
- v0.6.0: stable private-use release.
- Development pause after physical-device acceptance.
- Essential stability fixes only during the pause.

Retain existing signed APKs, the private Tailscale
release server and the native updater.

Use the Galaxy M51 as the reference device.

### Deferred development

- GitHub-based signed APK distribution.
- Optional Neovim/LazyVim mobile IDE.
- Additional CLI and Assistant providers.
- Local WATTS installation and update management.
- Comprehensive optimization and security hardening.
- Stable v1.0.0 and potential community release.

Preserve inherited open-source licensing.
No commercial release, Google Play or iOS targets.
Public distribution requires owner approval.

Voice and hands-free interaction remain post-v1.0.0.

These priorities supersede earlier release ordering.


## Owner UI refinement and release priorities

These requirements supersede conflicting earlier
implementation priorities.

### Continuous refinement

Every future feature milestone includes continuous UI and performance refinement of what it touches.

### OMA-014 — Workspace and terminal UX

Target: v0.6.0.

**Status:** implemented. Tests, debug build and device acceptance are pending.

- Shell opens the most recently used local shell.
- Create a shell only when no local shell exists
  and the user selects Shell.
- Default names: Shell [0], Shell [1], etc.
- Preserve explicit user-defined session names.
- Session icons identify local shell, SSH and CLI.
- Closing the final session does not exit OmaTerm.
- Show an empty workspace when no sessions remain.
- Preserve running-process termination confirmations.
- Remove redundant session sidebar settings control.
- Replace sidebar footer with Terminal settings.
- Retain explicit new-session creation via a plus button.
- Do not show the keyboard automatically at startup.
- Show keyboard on terminal interaction.
- Add a slim, theme-aware workspace header:
  logo, OmaTerm version and active workspace name.
- Keep original lightning bolt icon for CLI.
- Enable Assistant in the default shortcut bar.
- Preserve existing user navigation preferences.
- More remains pinned at the right.
- Maximum five configurable shortcuts plus More.
- Update stock welcome message to include Assistant.
- Include IDE in the welcome message when implemented.
- Preserve user-modified welcome messages.

### OMA-011B — Assistant and SSH acceptance

**Status:** automated validation passed (all Gradle tests and the debug build, reported by the owner). Physical-device
acceptance is **pending**.

- Validate the optional embedded Assistant.
- Preserve terminal sessions when switching views.
- Retain browser-backed Custom Tabs as fallback.
- Support only authorized provider authentication.
- Do not extract authentication cookies or tokens.
- Do not use unsupported private conversation APIs.
- No project selected by default.
- Five conversation titles initially.
- Load more in batches of five.
- Load project conversations only when selected.
- Clearly distinguish local bookmarks from live history.
- Validate missing-OpenSSH installation assistance
  for SSH and remote CLI.
- No silent or repeated package installation.

### OMA-014B — Emulator acceptance corrections

Target: v0.6.0.

**Validation before the corrections**, of OMA-011B and OMA-014, reported by the owner: 323 debug and 323 release unit
tests, 15 release tooling tests, Android debug lint, and the signed release build with staging verification passed. The signed
candidate installed over v0.5.1 on an emulator.

**Emulator findings:**

- The welcome message repeated the workspace header, and `clear` showed a v0.4.0 header.
- More duplicated the Assistant entries of the bar.
- The header of the embedded Assistant showed only a truncated title.
- Anonymous ChatGPT messages worked in the embedded view. Signing in did not: after a Cloudflare check it moved to Chrome,
  which showed `client_id_not_found_in_session`, and an embedded retry stalled waiting for `auth.openai.com`.
- SSH failed with `library "libcrypto.so.4" not found`: openssh 10.7p2 was installed with openssl 3.6.1, since its
  dependency on openssl has no version. A **simulated** `apt-get -s install --reinstall openssl openssh` upgraded openssl,
  added openssl3 and removed nothing. The real repair and an SSH connection are **not verified**.

**Status:** The owner reported 332 debug and 332 release unit tests passing, 15 release tooling tests passing,
Android lint passing and signed emulator installation. WATTS Cloud launched using its configured absolute path.

- Stock welcome messages no longer show the name and version. The stock header after `clear` is removed.
- No Assistant entries in More while Assistant is in the bar.
- Embedded header with switch, title and refresh. Saved links without a project, and a name and link project editor.
- Sign-in steps stay out of the external browser. **Signed-in use is only supported in the browser.** The embedded view
  stays experimental. Why an embedded sign-in stalls is unknown.
- SSH and WATTS Cloud run `ssh -V` first, and offer a confirmed installation or repair. See
  [SSH](docs/shortcut-bar.md#ssh).

**Pending on an emulator and the Galaxy M51:** the upgrade from the first candidate, the header in all themes and with
TalkBack, sign-in in the browser, and the real OpenSSH repair with a connection.

### OMA-014C — CLI workspace navigation

**Status:** Implemented. Emulator acceptance and Galaxy M51 validation are pending.

- CLI returns to the selected running WATTS session across workspace navigation and activity recreation.
  The selector shows WATTS as the provider and offers Remote and Local. Long press opens it directly.
- The workspace selection expires with the session. Use **Remember across app restarts** to save a default.
  Reset clears both choices and keeps running sessions available.
- Local launch requires a runnable configured executable. Remote launch was verified by the owner with an
  absolute executable path. A bare command must be available in the non-interactive SSH environment.
  See [CLI setup](docs/shortcut-bar.md#cli).

The owner develops and accepts changes on the emulator first, refines the UI throughout development, and deploys
meaningful validated feature batches and release candidates to the physical Galaxy M51.

### OMA-014D — Generic CLI profiles

**Status:** Implemented. Manual profile-launch acceptance is pending.

- The CLI shortcut opens WATTS, Codex, Claude Code and custom profiles in ordinary interactive local or SSH terminals.
- Workspace selection, optional restart persistence and reset carry forward from OMA-014C. Profile identity, execution
  mode, host and launch configuration distinguish sessions. Editing and deleting profiles leave running terminals open.
- The owner verified interactive Codex inside an ordinary OmaTerm SSH session to the ThinkPad. Automatic profile launch
  and Claude Code compatibility still require manual validation.
- WATTS owns headless orchestration of external agents with `codex exec` and `claude -p`. See the [CLI guide](docs/shortcut-bar.md#cli).

Accept on the emulator first. Validate the release candidate on the physical Galaxy M51 before v0.6.0 release.

### OMA-014E — Final workspace and Assistant fixes

- Closing or successfully exiting the last shell leaves an empty workspace with **Start a shell**, Assistant and navigation.
  Idle service cleanup still runs, and explicit service Exit closes the activity.
- Assistant offers the saved-link picker on first use, remembers the selected destination, and exposes the picker by long
  press and through More.
- Regular Custom Tabs are the default. An opt-in Partial Custom Tab requests a resizable browser sheet at about 80% of the
  available window height. Authentication stays in the browser. The embedded WebView still has sign-in restrictions.

Emulator and Galaxy M51 acceptance remain pending. Check explicit close and natural shell exit, relaunch from the empty
workspace, notification Exit, and Assistant selection, resize and return on a supporting browser. Check regular browser
behavior on a browser without partial-tab support.

### v0.6.0 — Stable private-use release

Complete OMA-011B and OMA-014 through OMA-014E.

Validate on emulator and physical Galaxy M51:
- Full Gradle regression suite.
- Release tooling tests and GitHub CI.
- Signed APK installation and native upgrade.
- Settings, HOME and PREFIX persistence.
- Terminal and SSH session continuity.
- Theme and navigation behaviour.
- Assistant authentication and browser fallback.
- Session closing, keyboard and workspace navigation.
- Memory consumption and app responsiveness.

Retain the existing private Tailscale server,
signed APK distribution and native updater.

Pause feature development after owner acceptance.
Essential stability fixes only during the pause.

### OMA-015 — Local Assistant and onboarding

Proposed after v0.6.0, pending native runtime validation.

- Local-first Assistant, independent of CLI providers.
- Evaluate Liquid AI LFM as default model candidate.
- Reuse validated lightweight inference runtimes.
- Optional provider connection during first launch.
- Allow skipping external account connections.
- Default to local Assistant when available.
- Graceful operation without a downloaded model.
- Optional startup model warming.
- Never block terminal access on model initialization.
- Permit model unloading to reclaim memory.
- No mandatory large model bundled into the APK.

### OMA-016 — GitHub release updates

- Reuse the existing GitHub release source.
- Preserve signing and manifest verification.
- Retain private server until replacement is validated.
- No public APK distribution without owner approval.

### OMA-012 — IDE navigation integration

- Optional Neovim/LazyVim development profiles.
- Add IDE shortcut after implementation.
- Hide SSH from the default bar once IDE is available.
- SSH remains configurable and accessible.
- Preserve all existing user navigation choices.

### OMA-017 — Performance centre

Settings > Performance.

- CPU, memory and storage diagnostics.
- Local inference benchmarking.
- Prompt processing and generation speed.
- Time to first token and model loading time.
- Configurable inference threads and context size.
- Balanced, performance and low-memory profiles.
- Model load/unload and warm-start controls.
- Benchmark history and diagnostic reporting.
- Use Galaxy M51 as reference hardware.
- Distinguish total device RAM from application PSS.
- Reuse previous Liquid AI and llama.cpp experiments.
- Avoid unnecessary continuous monitoring.

### OMA-018 — Optimization and hardening

After local CLI installation management and
core Assistant/IDE functionality are operational.

- RAM, CPU, battery and storage optimization.
- Session lifecycle and settings persistence.
- Dependency and Android compatibility review.
- Update integrity and signing continuity.
- Licensing and attribution audit.
- Physical-device stability and regression testing.

Target: stable v1.0.0.

OmaTerm remains a private engineering tool.
Community release may be considered after maturity.
No commercialization, Play Store or iOS requirements.
Voice and hands-free interaction remain post-v1.0.0.
