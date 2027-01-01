# Assistant

Tap **Assistant** in the shortcut bar to resume the loaded embedded assistant, open the remembered or default provider,
or choose a provider on first use. Long press **Assistant**, use **More → Choose assistant**, or use the provider button
in the embedded header to switch. The destinations are [ChatGPT](https://chatgpt.com/), [Claude](https://claude.ai/)
and [Google Gemini](https://gemini.google.com/). Existing navigation order and visibility preferences still apply.

The embedded workspace creates a WebView when opened and keeps one provider page alive while you use the terminal.
Switching providers replaces the page. After activity recreation, a visible workspace restores a recognised provider
page without its query, fragment or authentication history. Other pages reopen at provider home. The overflow has
**Reload**, **Back**, **Home**, **Open in browser** and **Assistant settings**.

**Settings → Assistant** controls the default assistant, remembered selection, browser mode, experimental partial tabs
and experimental automatic sign-in popups. The existing embedded and partial-tab preferences carry forward.
**Reset website data** asks before clearing the app WebView’s cookies, cache and site storage across providers.
Project and conversation bookmarks are archived. Their models, settings implementation, data and migration remain
available for a future restoration. [Previous bookmark behaviour](https://github.com/fsilverio-dev/omaterm/blob/694fb829/docs/chatgpt.md).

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
| `WebClients` and activity lifecycle | Main-frame connectivity failures show an offline retry dialog. There is no dedicated HTTP-status callback. Renderer recovery tries the last site URL and can fall back to home. The activity pauses and resumes main and popup views, saves WebView history, and uses scripts, bridges and a snapshot overlay. | Main-frame network and HTTP failures show recovery and browser actions. Recovery waits for the user and avoids loops. The hidden workspace pauses views. Saved activity state contains a validated provider page and omits auth history. |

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

## Galaxy M51 acceptance

1. Run the [terminal checklist](shortcut-bar.md#galaxy-m51-terminal-acceptance), including the keyboard checks immediately above it.
2. Choose each provider in embedded mode. Check the bottom bar, provider switch, overflow, keyboard entry, navigation
   back to the same terminal and resume to the same provider page. Check portrait and landscape.
3. Exercise a direct ChatGPT sign-in and any available provider sign-in using the browser fallback. Record whether a
   popup appears, the visible error or HTTP status, and where Back returns. Keep account details and full auth URLs
   out of the record.
4. Check full-screen Custom Tabs for all providers. Try partial tabs and, where the browser offers it, minimisation.
   Close the tab and verify the original terminal and SSH connection are still active.
5. Cancel a website data reset, then confirm it. Verify embedded sign-in is cleared, the browser still has its
   own sign-in, and the provider selection persists. Verify the installed release and updater after an authorised
   signed upgrade.
