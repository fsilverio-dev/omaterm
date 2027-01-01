# Assistant

Tap **Assistant** in the shortcut bar to resume the loaded embedded assistant, open the remembered or default provider,
or choose a provider on first use. Use the provider button in the embedded header or long press **Assistant** to switch. The destinations are [ChatGPT](https://chatgpt.com/), [Claude](https://claude.ai/)
and [Google Gemini](https://gemini.google.com/). Existing navigation order and visibility preferences still apply.

The embedded workspace creates a WebView when opened and keeps one provider page alive while you use the terminal.
Switching providers replaces the page. **Continue last session** is enabled by default and saves the last supported
conversation or project separately for each provider. It restores that page on a provider switch or a fresh embedded
launch. Turning it off opens provider home on switches and fresh launches. **Remember selected assistant** separately
controls which provider opens. Only recognised page paths are retained. Callback URLs, queries and fragments are
discarded. Supported pages include ChatGPT conversations and projects, Claude chats and `/project/<id>`, and
Gemini conversations.
[Claude project URLs](https://platform.claude.com/docs/en/manage-claude/project-tags/project-ids).

When opening or returning to the Assistant, OmaTerm tries to focus the visible conversation composer so you can
use **More → Paste → Enter** immediately. It leaves existing focus alone and skips sign-in pages and ambiguous
editors. Tap the composer or use **More → Keyboard** to show Android’s keyboard.

The Assistant selector uses original themed symbols alongside the provider names. The overflow has **Reload**,
**Back**, **Home**, **Open in browser** and **Assistant settings**. In **More**, **Paste**, **Enter** and **Keyboard**
target the focused web editor, including an attached sign-in popup. Tap a text field first. Clear, Copy transcript,
and the other terminal-only actions are disabled until you return to the terminal. Settings and global controls are
still available. Assistant keyboard controls respect its focused editor and restore the terminal’s keyboard setting
when you leave. The explicit terminal shortcuts continue to switch workspaces.

**Settings → Assistant** controls the default provider, remembered selection and conversation continuation.
**Reset website data** asks before clearing app WebView cookies, cache, site storage and all saved provider pages.
The Assistant uses the existing WebView data directory after an upgrade. Legacy project and conversation bookmarks
remain in their local archive. [Previous bookmark behaviour](https://github.com/fsilverio-dev/omaterm/blob/694fb829/docs/chatgpt.md).

## Signing in and returning to the terminal

Sign-in windows opened by a tap can appear inside the Assistant. If sign-in fails, **Open in browser** opens the
provider home in the default browser, which uses its own sign-in session. Use Android Back or Recents to return to
OmaTerm.

## Pinned WebGPT comparison

Reviewed [WebGPT at `1ca50f75bdfc1fef6f4e1cf885e8b4f8962cb6fb`](https://github.com/MrHuaweiFan/WebGPT/tree/1ca50f75bdfc1fef6f4e1cf885e8b4f8962cb6fb).
The adapted popup handling retains the [WebGPT MIT notice](../app/src/main/assets/licenses/WebGPT-MIT.txt).

| Area | Pinned WebGPT | OmaTerm |
| --- | --- | --- |
| WebView creation and `SiteConfig` | Creates its main view at launch, sets a Pixel/Chrome user agent and supplies a blank `X-Requested-With` on explicit loads. It also configures viewport, zoom, media playback and its own WebView preflight and switcher. | One lazy platform WebView, stock identity and headers, with file and content access disabled and mixed content blocked. |
| `NavigationPolicy` | Treats ChatGPT and OpenAI domains as first-party, allows Google’s sign-in entry and known session-sync and country hops. It applies a separate iframe allowlist and hands unknown destinations to the browser. | Exact HTTPS origins scoped to the provider, with first-party auth and selected Google hops. Ordinary external links require a user gesture on modern Android. Unsupported sign-in transitions offer provider-home browser fallback. |
| `PopupManager` | Accepts window creation without a gesture, initially keeps the child detached, attaches once it has in-app content, and defers destruction from callbacks. Child views have their own clients. | One detached child per parent. A gesture is required. Back closes the child, and replacing the provider drops old callbacks. |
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
Use **Open in browser** for Claude sign-in. That login belongs to the browser. No verified
blocked Claude callback or popup defect justified adding a Claude-specific exception.
[Google web sign-in support](https://developers.google.com/identity/gsi/web/guides/supported-browsers)
· [FedCM migration](https://developers.google.com/identity/gsi/web/guides/fedcm-migration)
· [Claude sign-in options](https://support.claude.com/en/articles/13189465-log-in-to-your-claude-account).

## Galaxy M51 acceptance

Before resetting any data, upgrade the v0.6.4 installation using the same release signing certificate and
bootstrap variant. Confirm that existing ChatGPT and Gemini Google sessions and Claude email sessions still open
signed in. The owner validated these sign-in methods on v0.6.4. Claude Google sign-in in the WebView remains a known
limitation. Repeat interactive sign-in after validating the upgrade.

1. With a local and SSH session open, enter the embedded Assistant and focus a composer or form field. Open
   **More**, verify terminal actions are unavailable, then use Paste, Enter and Keyboard. Check that the original
   terminals receive no input. Repeat with a sign-in popup and try Settings from More.
2. Visit a conversation in each accessible provider. Switch providers and relaunch OmaTerm, then verify each
   supported page restores. Turn off **Continue last session** and check that provider switches open home. Cancel
   and then confirm a website reset, and verify that provider pages reopen at home and browser sign-in survives.
3. Repeat ChatGPT Google 2FA. Check whether the provider returns and the warning clears. If verification stays
   visible, check **Assistant overflow → Back** and note the visible error, browser/WebView versions and whether
   the sign-in was in a popup. Keep account information and full redirect URLs out of the record.
4. Repeat Gemini Google and Claude email sign-in. Check Claude through browser fallback and
   return to the same terminal workspace. Exercise the terminal keyboard, Paste, Enter and Clear on local and SSH
   prompts. [Terminal checklist](shortcut-bar.md#galaxy-m51-terminal-acceptance).
