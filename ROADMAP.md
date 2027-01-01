# OmaTerm roadmap

**Repository:** [fsilverio-dev/omaterm](https://github.com/fsilverio-dev/omaterm) · **Upstream:** [termux/termux-app](https://github.com/termux/termux-app) · **Reference hardware:** Galaxy M51, Android 12, 6 GB RAM.

**Decision date:** 2027-01-01. OmaTerm is an **independent, local-first Android engineering environment**, not a mandatory WATTS front end. Existing terminal, SSH, theme, private updater and interactive external CLI features remain. The dedicated OmaTerm Assistant is **separate** from WATTS-006 intelligence. WATTS Local is deferred post-v1.0 until mature; remote WATTS via SSH remains supported. Keep private distribution; public APK/Play Store launch requires separate approval.

## Implementation order

| Version | Deliverable | Acceptance gate |
| --- | --- | --- |
| **v0.6.4** | OMA-017C embedded Assistant refinements: contextual More actions, Paste/Enter/Keyboard, per-provider Continue last session, themed icons, auth recovery | Local tests/build/lint passed at `f60549c7`; signed install and M51 authentication, focus, shortcut and persistence checks **pending** |
| **v0.8.0** | OMA-012: optional native Termux Neovim/LazyVim/Everforest IDE profile | Local offline editing, no existing config overwritten, reversible install, M51 RAM/launch/keyboard benchmark; native launcher only if useful |
| **v0.9.0** | **OmaTerm Local Assistant**: optional llama.cpp, model lifecycle, independent system instructions and curated OmaTerm knowledge | Resolve earlier M51 `llama-server --version` exit 139; one reproducible on-device completion; offline shell/SSH unaffected; model not bundled in APK |
| **v0.9.5** | Performance and customization: resource diagnostics, workload benchmarking, on-demand unload, navigation and usability | Compare total Android RAM against app/process-tree PSS; no forced background inference, reversible settings |
| **v0.9.6** | **OmaTerm Assistant engineering integration only**: project/terminal context, read-only tools initially, explicit bounded capabilities and approvals | Demonstrate useful offline terminal/IDE workflow; no WATTS Local integration or mandatory SSH/cloud |
| **v1.0.0** | Stable release: regression, data migration, security/licensing review, docs and device acceptance | Physical M51 validation of core functions, signed-update continuity; remain private unless explicitly approved |
| **v1.1.0** | Optional **voice-to-text** for the OmaTerm Assistant | Dictation and editing without launching tools or taking actions automatically; typing remains available |
| **v1.2.0** | Optional **hands-free control** | Clear feedback, safe wake/activation, explicit confirmation for consequential actions, manual escape/override |
| **Post-v1.0** | Optional **WATTS Local** packaging/integration and advanced agent harnesses, when ready | Independent versioned integration; no change to core OmaTerm ownership |

These are **planned versions**, not shipped promises. Preserve milestone/issue IDs where already published; do not reinterpret historical releases as completed features.

## Architecture and responsibility boundaries

- **OmaTerm owns** Android workspace and session UI, browser-backed providers, mobile IDE, local Assistant instructions/knowledge, on-device context gathering, optional guarded terminal tools and its own update/signing lifecycle.
- **WATTS owns** its runtime intelligence, instruction/knowledge system (WATTS-006), engineering orchestration, permissions and capability execution. OmaTerm may run remote WATTS through ordinary SSH CLI profiles today. Native WATTS Local is **not** a v1.0 gate.
- **Inference is infrastructure:** a llama.cpp process/model may eventually be shared or run independently; separate contexts, knowledge, tools and approvals remain mandatory. Prefer one on-demand model on the M51. Do not infer that 8 GB devices can run two concurrent models without actual benchmarking.
- **Android app remains usable** offline, without configured account, CLI harness, SSH host, model or inference process. Do not embed GGUF weights in APK; no hidden background service, credential extraction, web scraping or unsupported provider integration.
- **Upstream compatibility:** preserve PTY, Termux prefix/bootstrap, package manager, plugin signing constraints, upstream license and notices; avoid rewrites for UI or model features.

## Release and physical-validation history

| Release | Implementation and evidence | Open limitations |
| --- | --- | --- |
| v0.0.1 | OMA-001 upstream baseline, emulator validation; source tag | Initial physical validation historical |
| v0.1.0 | OMA-002 visual foundation, Everforest, welcome/branding; PR #4 | Historical license/asset checks retained |
| v0.2.0 | OMA-003 session launcher and SSH/WATTS profiles; PR #6 | WATTS remote CLI distinct from WATTS Local |
| v0.3.0 | OMA-008A themes: Everforest, Solitude, Ethereal, Tokyo Night; PR #7 | Palette provenance/licensing review where noted |
| v0.4.0 | OMA-010A signed private APK and native updater | Public distribution deferred |
| v0.5.0 | OMA-011A custom tab and navigation/terminal usability; PR #13; private signed update on emulator and M51 | No demonstrated browser memory reduction |
| v0.5.1 | OMA-013 UX fixes; PR #14 | Some historical manual acceptance incomplete |
| v0.6.0 | OMA-011B / OMA-014 assistant and generic CLI workspaces; PR #16, CI passed; GitHub `main` reference | Native login/partial Custom Tab experimental |
| v0.6.2–v0.6.3 | Further local release preparations and M51 use: keyboard/Clear, browser providers, interactive remote Codex and signed-update workflow | Verify exact tagged/published state before asserting it |
| **v0.6.4 candidate** | OMA-017C at `3b64ce29`; version bump `f60549c7`, `100008`; Gradle `test assembleDebug :app:lintDebug` and 15 distribution tests passed | **Not yet demonstrated:** pushed release branch, CI, signing, private publication, M51 installation or v0.6.4 acceptance |

Source baseline on GitHub `main` is v0.6.0; newer work above was reported from the maintainer's *local ThinkPad checkout*. Do not silently call it published or merged.

### v0.6.4 M51 acceptance checklist

1. Assistant More stays within Assistant. Paste/Enter/Keyboard act on focused page or sign-in popup. Terminal-only actions (including Clear and Copy transcript) are disabled. Global Settings remains available.
2. Continue last session remembers each provider's recognised project/conversation across provider switches and restart, independently of Remember selected assistant. Disable to open home. Intentional website reset clears provider last pages but preserves archived bookmarks.
3. ChatGPT Google 2FA: try automatic success-event recovery, use manual Back when the verification page remains. Confirm no sticky warning; verify Gemini stays authenticated. Claude embedded Google sign-in still loops; browser fallback is acceptable, not an acceptance blocker.
4. Return to shell and SSH; validate typing, IME, Paste, Enter, Clear, session switching and no unwanted terminal mutations.
5. In-place signed upgrade retains `$HOME`, `$PREFIX`, profiles, themes, SSH and settings. No signing-key reset or uninstall.
6. Capture app/process-tree PSS separately from total system RAM, and compare repeatable idle/workload baselines.

## OmaTerm Local Assistant (v0.9.0)

**Goal:** offline help with *OmaTerm itself*, including Android/Termux configuration, terminal errors, safe session guidance and local IDE support. Use WATTS-006's lessons about instructions + retrieval + typed capability proposals, but own separate documentation, schema and feature boundaries.

**Minimal implementation path:** (A) get native llama.cpp executable running reliably on the physical M51; (B) benchmark one quantized 1–2B model, prefill/decoding, idle and peak memory and thermals; (C) expose an optional loopback interface, start/stop/unload explicitly; (D) introduce an independent OmaTerm instructions/knowledge bundle, with versioned retrieval; (E) offer a local Assistant view without duplicating cloud WebView state; (F) defer tool execution to v0.9.6.

**Known technical risk:** the earlier experimental M51 llama.cpp `llama-server --version` exited 139 even without `LD_PRELOAD`; do not present previous model downloads as a successful functioning local server. Treat working inference and measurements as required gates. Maintain offline terminal use during server failure, low memory, rotation or network loss.

## Mobile IDE (v0.8.0)

**OMA-012 / [issue #10](https://github.com/fsilverio-dev/omaterm/issues/10).** Reuse native Termux Neovim/Git/ripgrep/fd, optional LazyGit/tmux and a small isolated configuration such as `NVIM_APPNAME=omaterm-ide`. Pin and trim LazyVim, use Everforest, preserve user `~/.config/nvim`, avoid default Mason/LSP/parser builds and new Android dependencies. Benchmark locally (plain Neovim versus trimmed LazyVim versus remote Neovim), include airplane-mode test, keyboard/IME, startup, disk, process-tree PSS, sessions and rollback. Add an editor shortcut/launcher after the profile demonstrates value. No mandatory WATTS.

## OmaTerm Assistant engineering (v0.9.6)

Implement a **dedicated OmaTerm** context and tool layer: distinguish local shell, remote SSH and editor project; report execution host and selected working directory; inspect first, then offer typed, validated, auditable actions with explicit approval. Example safe tests: explain terminal errors from selected text, report device memory, open a local project in Neovim, or list available sessions. Do not paste untrusted model output directly into a live shell or silently execute commands. Keep WATTS-006 integration entirely optional and post-v1.0.

## Performance and memory evidence

The user's January 1 Galaxy M51 observation: approx. **1.9–2.0 GB** Android clean idle versus **2.9 GB** with local shell, SSH, interactive Codex-on-ThinkPad and embedded Assistant available. Indicative incremental total device RAM **0.9–1.0 GB**, not application PSS. Earlier observations were 2.8 GB single terminal, 2.9 GB shell+SSH, 2.9 GB WATTS SSH and 3.1 GB OmaTerm plus a browser-based ChatGPT conversation. Baselines differ, so a controlled 200 MB saving is **not established**. Remote Codex inference/engineering processes execute on the ThinkPad.

Track `dumpsys meminfo` PSS, WebView renderer memory, shared/system memory, GPU allocations, CPU/battery, and peak inference allocations separately. Proposed targets (not performance claims): no mandatory background AI, one live embedded provider, model unload on demand, ≤1 GB incremental total system memory for current integrated nonlocal-inference workspace where replicable. On 6 GB prefer sequential shared inference, 8 GB independent models only after concurrent device testing.

## Historical milestones and references

Keep the original identifiers and issue links for traceability, **without carrying obsolete implementation order into the current plan**:

| Identifier | Historical meaning | Current disposition |
| --- | --- | --- |
| OMA-001 / 002 / 003 / 008 | Upstream baseline, themes, launcher | Completed foundations |
| OMA-010A | Signed releases, native updater, private Tailscale distribution | Established; regression and private release checks continue |
| OMA-011A / [#8](https://github.com/fsilverio-dev/omaterm/issues/8) | Project-scoped ChatGPT browser experiment | Implemented; browser fallback and privacy boundary remain |
| OMA-011B / 013 / 014 | Assistant workspace, UX, CLI, SSH corrections | Implemented through the v0.6.x line |
| OMA-015 / 016 / 017 | Historical planning labels reused across local experiments | Do **not** infer implementation status from ID alone; refer to named release/commit |
| OMA-017C | Assistant refinement | Implemented locally; physical-device acceptance pending |
| OMA-012 / [#10](https://github.com/fsilverio-dev/omaterm/issues/10) | Optional local Neovim IDE | Next feature, v0.8.0 |
| OMA-004 / 005 / 006 / 007 | Early **WATTS-owned** local CLI, inference, knowledge and structured connectivity design | **Superseded as v1.0 dependencies**; reconsider only with future WATTS Local integration |
| OMA-009 | Original voice/hands-free umbrella | Split into v1.1 voice-to-text and v1.2 hands-free |

## Development and release policy

Keep changes small, reversible and testable. Use the signed private update pipeline, existing Tailscale server and native in-place update; no public APK distribution or new key without approval. Treat release branches and local builds as distinct from GitHub pushes, PR merges, tags, private server publication and physical installation. Maintain source licensing, Termux compatibility and `com.termux` migration warnings.

**Next:** physically accept v0.6.4; refresh README/roadmap against the resulting release state; begin the optional local IDE profile. WATTS Local should not interrupt OmaTerm's independent roadmap.
