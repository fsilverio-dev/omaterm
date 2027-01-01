# Assistant

Tap **Assistant** in the shortcut bar to resume the loaded embedded assistant, open the remembered or default provider,
or choose a provider on first use. Long press **Assistant**, use **More → Choose assistant**, or use the provider button
in the embedded header to switch. The destinations are [ChatGPT](https://chatgpt.com/), [Claude](https://claude.ai/)
and [Google Gemini](https://gemini.google.com/). Existing navigation order and visibility preferences still apply.

The embedded workspace creates a WebView when opened and keeps one provider page alive while you use the terminal.
Switching providers replaces the page. **Continue last session** is enabled by default and saves the last supported
conversation or project separately for each provider. It restores that page on a provider switch or a fresh embedded
launch. Turning it off opens provider home on switches and fresh launches. **Remember selected assistant** separately
controls which provider opens. Only recognised page paths are retained. Callback URLs, queries and fragments are
discarded. Supported pages include ChatGPT conversations and projects, Claude chats and `/project/<id>`, and
Gemini conversations. Custom Tabs own their own browsing history.
[Claude project URLs](https://platform.claude.com/docs/en/manage-claude/project-tags/project-ids).

The Assistant selector uses original themed symbols alongside the provider names. The overflow has **Reload**,
**Back**, **Home**, **Open in browser** and **Assistant settings**. In **More**, **Paste**, **Enter** and **Keyboard**
target the focused web editor, including an attached sign-in popup. Tap a text field first. Clear, Copy transcript,
and the other terminal-only actions are disabled until you return to the terminal. Settings and global controls are
still available. Assistant keyboard controls respect its focused editor and restore the terminal’s keyboard setting
when you leave. The explicit terminal shortcuts continue to switch workspaces.

**Settings → Assistant** controls the default assistant, remembered selection, browser mode, experimental partial tabs
and experimental automatic sign-in popups. The existing embedded and partial-tab preferences carry forward.
**Reset website data** asks before clearing app WebView cookies, cache, site storage and all saved provider pages.
Project and conversation bookmarks remain archived with their data and migration.
[Previous bookmark behaviour](https://github.com/fsilverio-dev/omaterm/blob/694fb829/docs/chatgpt.md).

## Signing in and returning to the terminal

A Custom Tab uses the selected browser’s session. The embedded WebView has its own session. If embedded sign-in
fails, **Open in browser** opens provider home in the default browser so you can start sign-in there. Use the Custom
Tab close button or Android Back to return to the previous workspace. For an ordinary browser window, use Android
Recents. OmaTerm has no provider authentication callback.

The previous partial-tab intent requested a height but used plain `startActivity` without a browser session. Chrome’s
partial-tab prerequisite is a result launch or a Custom Tabs service session. OmaTerm now uses a result launch
and lets the browser choose whether it can show a partial tab. Support varies by browser and version. Chrome’s
minimisation is browser-owned picture-in-picture, introduced in M124. On the M51, record the browser package and
version and check whether the browser offers picture-in-picture and whether it is enabled. The device-specific cause
remains unverified. [Partial Custom Tabs](https://developer.chrome.com/docs/android/custom-tabs/guide-partial-custom-tabs/)
· [Browser support](https://developer.chrome.com/docs/android/custom-tabs/browser-support/)
· [Minimised Custom Tabs](https://blog.google/chromium/multi-tasking-with-minimized-custom-tabs/).

## Pinned WebGPT comparison

Reviewed [WebGPT at `1ca50f75bdfc1fef6f4e1cf885e8b4f8962cb6fb`](https://github.com/MrHuaweiFan/WebGPT/tree/1ca50f75bdfc1fef6f4e1cf885e8b4f8962cb6fb).
The adapted popup handling retains the [WebGPT MIT notice](../app/src/main/assets/licenses/WebGPT-MIT.txt).

| Area | Pinned WebGPT | OmaTerm |
| --- | --- | --- |
| WebView creation and `SiteConfig` | Creates its main view at launch, sets a Pixel/Chrome user agent and supplies a blank `X-Requested-With` on explicit loads. It also configures viewport, zoom, media playback and its own WebView preflight and switcher. | One lazy platform WebView, stock identity and headers, with file and content access disabled and mixed content blocked. |
| `NavigationPolicy` | Treats ChatGPT and OpenAI domains as first-party, allows Google’s sign-in entry and known session-sync and country hops. It applies a separate iframe allowlist and hands unknown destinations to the browser. | Exact HTTPS origins scoped to the provider, with first-party auth and selected Google hops. Ordinary external links require a user gesture on modern Android. Unsupported sign-in transitions offer provider-home browser fallback. |
| `PopupManager` | Accepts window creation without a gesture, initially keeps the child detached, attaches once it has in-app content, and defers destruction from callbacks. Child views have their own clients. | One detached child per parent. A gesture is required by default. The experimental setting permits a non-gesture popup during a recognised sign-in. Back closes the child, and replacing the provider drops old callbacks. |
| Cookies and DOM storage | DOM storage in both views, database storage in the popup, third-party cookies disabled for the main page and enabled for the popup. Cookies are flushed on page completion and activity pause. | Same third-party cookie split, DOM storage in both views, and cookie flush on popup close, successful site finish and activity stop. Browser cookies stay in the browser. |
| Popup completion | Returns the popup’s final ChatGPT URL to the parent. If a known login child closes or loses its renderer, it can flush and reload home once. | Restores the previous safe provider page or home after a first-party return or a recognised auth popup’s script close. Renderer or HTTP failures offer explicit recovery. |
| `WebClients` and activity lifecycle | Main-frame connectivity failures show an offline retry dialog. There is no dedicated HTTP-status callback. Renderer recovery tries the last site URL and can fall back to home. The activity pauses and resumes main and popup views, saves WebView history, and uses scripts, bridges and a snapshot overlay. | Main-frame network and HTTP failures show recovery and browser actions. A subsequent provider return can clear an auth warning. Renderer recovery waits for the user. The hidden workspace pauses views. Saved activity state contains a validated provider page and omits auth history. |

The old OmaTerm allowlist could stop a Google redirect even before the provider evaluated the WebView. It also
rejected automatic popups and could leave the parent on a login page after a script-driven close. Those differences
can explain individual failures, but the reported M51 result has no recorded redirect or main-frame HTTP status.
WebGPT’s custom browser identity confounds a standalone comparison. A build using the stock WebView identity,
with the same M51 WebView version, account, sign-in method and network, would provide a better control.
Failure in both points toward a shared WebView or provider limitation. Success only in the control points toward
differences in integration and routing. Google’s published OAuth policy disallows embedded user-agents.
[Google OAuth policy](https://developers.google.com/identity/protocols/oauth2/policies).

If embedded sign-in remains unreliable, use a browser-backed Assistant workspace as the supported architecture.
Keep provider selection and terminal navigation native and let the browser own sign-in, sessions and available tab
controls. Keep a full-screen Custom Tab or ordinary browser window available on devices without partial tabs.

## OMA-017C authentication recovery

On v0.6.3, the M51 completed ChatGPT Google 2FA and recovered the signed-in page via **Assistant overflow → Back**.
Source inspection found that a failed main-frame navigation could suppress later successful finish callbacks until
manual recovery cleared the flag. A popup could also be dismissed on the first HTTP error, before its flow could
finish. A later allowed navigation now gets its own error state. A successful recognised provider return clears the
stale warning, and an auth popup can finish the provider return or close itself before OmaTerm restores the parent.
If the verification page emits neither event, use **Back**. Activity resume alone does not identify completion.
The exact redirect sequence that produced the M51 warning is unverified.

Gemini reused the existing Google WebView session in physical v0.6.3 testing. Claude recognised the account but
returned to its login page. Chrome's account selector could be FedCM or another Google sign-in UI. Its appearance
alone cannot distinguish a provider callback failure from a browser capability or policy difference. Google does
not support Android WebView for its web sign-in client. Claude's embedded Google sign-in remains a known issue.
Use **Open in browser** or Custom Tab mode for Claude sign-in. That login belongs to the browser. No verified
blocked Claude callback or popup defect justified adding a Claude-specific exception.
[Google web sign-in support](https://developers.google.com/identity/gsi/web/guides/supported-browsers)
· [FedCM migration](https://developers.google.com/identity/gsi/web/guides/fedcm-migration)
· [Claude sign-in options](https://support.claude.com/en/articles/13189465-log-in-to-your-claude-account).

## Galaxy M51 acceptance

1. With a local and SSH session open, enter the embedded Assistant and focus a composer or form field. Open
   **More**, verify terminal actions are unavailable, then use Paste, Enter and Keyboard. Check that the original
   terminals receive no input. Repeat with a sign-in popup and try Settings from More.
2. Visit a conversation in each accessible provider. Switch providers and relaunch OmaTerm, then verify each
   supported page restores. Turn off **Continue last session** and check that provider switches open home. Cancel
   and then confirm a website reset, and verify that provider pages reopen at home and browser sign-in survives.
3. Repeat ChatGPT Google 2FA. Check whether the provider returns and the warning clears. If verification stays
   visible, check **Assistant overflow → Back** and note the visible error, browser/WebView versions and whether
   the sign-in was in a popup. Keep account information and full redirect URLs out of the record.
4. Verify Gemini still opens with the existing Google WebView session. Check Claude through browser fallback and
   return to the same terminal workspace. Exercise the terminal keyboard, Paste, Enter and Clear on local and SSH
   prompts. [Terminal checklist](shortcut-bar.md#galaxy-m51-terminal-acceptance).
