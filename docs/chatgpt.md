# Assistant: ChatGPT companion

**Assistant** opens a saved ChatGPT link or the start page in your browser's Custom Tab by default. Close the tab to
return to the workspace you left. Assistant is also available with no shell running. See
[navigation settings](shortcut-bar.md#navigation-settings).

| Action | Opens |
| --- | --- |
| Tap **Assistant** | The picker on first use or if the saved destination is unavailable. Otherwise it reopens the selected conversation, project page or start page |
| Long press **Assistant** in the bar, or choose **More → Assistant conversations** | The picker, with **Open ChatGPT**, your saved conversations, and **Manage** |
| **Settings → Assistant** | Browser options and saved projects and links |

OmaTerm only knows the links that you saved. It cannot see which conversation is open in the tab, or go to another one in it, so
a conversation that you start or select in ChatGPT is not remembered.

## Projects and conversations

These are optional bookmarks, stored on this device. They are **not** the projects or history of your account, which
ChatGPT shows in its own page. Add them in **Settings → Assistant**, or with **Manage** in the picker. Nothing is found or
added automatically.

| Field | Meaning |
| --- | --- |
| Project name | Any text. It can be changed, and does not need to be unique |
| ChatGPT project link | The private page of a ChatGPT project. Needed for a new bookmark |
| Conversations | A name and a private link for each, either in a project or under **No project** |

A folder or remote label that an earlier version stored with a project is kept, but no longer shown or edited. A project of
an earlier version without a link is kept too.

The picker lists **Open ChatGPT** first, then **Open in browser** if the embedded view is on, and the last opened
conversation as **Continue**. Each list marks the conversation that was last opened. Selecting the start page or a project
page makes it the next destination while keeping **Continue** available. If you remove the selected bookmark, the next tap
opens the picker.

**Edit project** and each conversation have a **Remove** button, and **Remove all saved links** resets everything. This only
removes the links in OmaTerm, and nothing in ChatGPT or the browser.

### Accepted links

Copy the link from the address bar of your browser:

- `https://chatgpt.com/c/<id>`
- `https://chatgpt.com/g/g-p-<id>/c/<id>`, for a conversation of a project, or of a GPT with `g-<id>`
- `https://chatgpt.com/g/g-p-<id>/project`, only for the project link

Only HTTPS and exactly `chatgpt.com` are accepted, without a user name or port. Public `/share/` links and all other pages
are rejected. The query and fragment are removed, since a query can contain a prompt. Links are checked when they are saved
and again when they are opened. This does not limit where the browser goes afterwards, like for signing in.

## Embedded view (experimental)

Off by default: **Settings → Assistant → Embedded view**. **Assistant** then shows ChatGPT in a WebView above the shortcut
bar, with a header of **Switch conversation** (the picker), the name of the bookmark that is shown, and **Refresh**.
**Shell** and other terminal actions of the bar and More menu, or **Back** on the first page, return to the terminal. The page
stays loaded until the activity is destroyed.

The main view and its child share WebView cookies and have DOM storage enabled. Third-party cookies are disabled
in the main view and enabled in the child. OmaTerm flushes cookies on popup closure, successful main-frame return
from sign-in, and when the activity stops. Existing cookies and website storage are kept. Sign out from ChatGPT
to end the embedded session.

A child that returns from first-party sign-in to a supported ChatGPT page closes and resumes the parent at the
conversation or selected destination. Back dismisses the child first and loads ChatGPT home if the parent is
still in sign-in or has failed. After a blocked navigation, load error or renderer failure, use **Refresh**,
**Back**, or **Switch conversation → Open ChatGPT** to return home. Refresh still reloads healthy pages.
Reopening a bookmark loads it again after a failure, and returning through the Assistant shortcut resumes a
healthy conversation. Cancelling or recovering to home keeps the bookmark available in the picker. Load and
renderer errors wait for user action, so they cannot trigger an automatic reload loop.

Ordinary external links open in the browser. If an identity provider or the site blocks embedded sign-in,
use **Open in browser** to start from the selected bookmark or ChatGPT home in the configured Custom Tab.
The browser uses its own session. A site can report a sign-in error inside an HTTP 200 page. In that case,
use **Switch conversation → Open ChatGPT** or the Custom Tab option in the picker.

Google and other third-party OAuth flows should be started in the browser. Embedded first-party sign-in
and persistence still need M51 verification. OmaTerm uses the installed WebView's normal identity and
leaves provider security checks in effect. File upload, downloads and voice remain unsupported.

### WebGPT reference

Adapted from [WebGPT at `1ca50f75bdfc1fef6f4e1cf885e8b4f8962cb6fb`](https://github.com/MrHuaweiFan/WebGPT/tree/1ca50f75bdfc1fef6f4e1cf885e8b4f8962cb6fb).
The bundled [MIT notice](../app/src/main/assets/licenses/WebGPT-MIT.txt) preserves upstream attribution.

- `MainActivity.kt` disables third-party cookies in the main view, and `PopupManager.kt` enables them in the
  child. OmaTerm previously disabled them in both. `PopupManager.kt` also supplies the WebView transport,
  shared cookie flush and deferred teardown pattern.
- WebGPT's `WebClients.kt` forwards window creation without checking the gesture flag. Its popup manager keeps
  a list of children, attaches them when needed, and enables multiple windows and automatic script-opened
  windows in children. OmaTerm still requires a user gesture and limits the main view to one child, with no
  nested windows. The source difference establishes which requests OmaTerm would reject. A first-party flow
  that needs either behavior has yet to be observed on the M51.
- WebGPT reloads its parent once when a login child closes without completing and attempts bounded renderer
  recovery. OmaTerm uses the selected destination on a first-party return and waits for user recovery after
  blocked navigation or renderer failure.
- `NavigationPolicy.kt` and `WEBSITE_SPECIFICS.md` inform first-party redirect handling and tracking the sign-in chain.
- `MainActivity.kt` informs reopening the conversation after activity recreation. OmaTerm stores only a validated
  destination, with query and fragment removed from conversation and project links.
- Upstream's Chrome user-agent override, header override, Google host hops, and WebView switching are excluded.
  The local upstream checkout is shallow. Its Fastlane entries 79, 106 and 110 describe the OAuth child window
  and redirect and teardown changes.

### OMA-016C device acceptance

First-party authentication remains unconfirmed on the physical Galaxy M51 (Android 12, ARM64).
For an authorized debug test on that device, filter Logcat with `adb logcat -s OmaAssistant:D '*:S'`.
The debug-only tag reports WebView provider and version, popup decisions, navigation hostnames, sign-in
transitions, main-frame HTTP errors and recovery events. It omits full URLs and page data.

1. Record the installed WebView provider and version. With a shell, SSH and WATTS session running, leave
   unsent input in the terminal and open the embedded Assistant.
2. Try OpenAI first-party sign-in. Record whether it uses the main view or a child, whether the child
   needs a gesture or another child window, and whether a private bookmarked conversation opens after sign-in.
3. Hide and reopen the Assistant, rotate the device, then restart OmaTerm normally. Confirm the
   conversation and expected sign-in state on each return, with existing bookmarks intact.
4. Cancel a sign-in popup with Back. Test a blocked provider redirect and an offline load failure.
   Verify that Back, Refresh and **Open ChatGPT** allow recovery, a bookmark can be reopened, and the
   logs show no automatic retries. If a renderer failure occurs, check that the same controls recover it.
5. Open the bookmark through the configured Custom Tab and verify browser sign-in there. Return to the
   terminal and check the existing sessions, unsent input, settings and installed packages.

## The picker

No project is selected at first, and the conversations under **No project** are listed. Tapping a project lists its saved
conversations instead. Either list shows five at a time, with **Load more**.

## Browser

The default browser is used if it supports Custom Tabs, or else another installed one that does. If there is none, or it
cannot be started, OmaTerm offers to open an ordinary browser window, and does so only if you confirm.

The browser owns the sign-in, cookies, cache and page. OmaTerm sets the colours of the toolbar and navigation bar to those of
the selected theme, as far as the browser supports it. It does not read or change the page, connect to the browser service,
or load anything before you open a link. There are no new permissions.

### Partial Custom Tab (experimental)

Enable **Settings → Assistant → Partial Custom Tab** to request a sheet at roughly 80% of the available window height.
A supporting browser lets you resize and dismiss it. Closing it returns to the existing workspace and terminal session.
Sizing, resizing and whether the tab appears as a sheet depend on the browser and device. Browsers without partial-tab
support can open a regular Custom Tab, and the existing ordinary-browser fallback applies if Custom Tabs are unavailable.

The sheet uses the browser's own authentication and cookies, including for existing bookmarks. This is an alternative
browser surface for signed-in use. The embedded WebView's authentication restrictions still apply. With the embedded view
enabled, **Open in browser** uses the selected Custom Tab option.

## Storage and privacy

The names and links are in the private `omaterm_chatgpt` preferences of the app. They are not encrypted separately, not
logged, and not included in Android backups. No conversation content, passwords or tokens are stored.

## Limitations

- If the default browser does not support Custom Tabs, another browser is used, in which you may not be signed in.
- ChatGPT can change the format of its links, and OmaTerm would then have to be updated. Links with percent-encoded
  characters are not accepted.
- Only one tab is opened at a time from OmaTerm. This does not cover tabs that the browser already has.
- Starting OmaTerm from the launcher while a tab is open can close the tab, since Android returns to the terminal. The
  conversation is still in ChatGPT.
- Android can end background apps if memory is low. The tab does not protect the terminal from this.
- Offline and sign-in errors are shown by the browser.
- The page does not follow the theme.

## Implementation

- **`ChatGptBookmarks`** stores the projects, with stable IDs, and **`ChatGptUrl`** validates links.
- **`ChatGptLauncher`** finds the browser and creates the intents. **`LaunchGuard`** ignores further launches until the user
  returns, or for 5 seconds if the browser does not cover the terminal.
- The tab is started from the terminal activity, in the same task. Sessions belong to `TermuxService` and are not touched.
- The dialogs are fragments, so they and their input are kept when an activity is recreated.

### Dependency

`androidx.browser:browser:1.9.0`, for the Custom Tabs intent and for finding a browser. 1.10.0 requires `minSdk` 23, and
OmaTerm keeps `minSdk` 21 and `targetSdk` 28. 1.9.0 was resolved and built with OmaTerm, see below.

A `<queries>` element is not needed for `targetSdk` 28. It must be added for `targetSdk` 30 or newer, or else browsers are
not found.

## Future conversation selector

Requirements for a later selector with conversations from ChatGPT, which is **not implemented**. The picker pages saved
links only. It is part of [OMA-011B](../ROADMAP.md#oma-011b--embedded-assistant-experiment):

- No project is selected by default.
- It shows five conversation titles at first, and loads more in batches of five.
- The conversations of a project are only retrieved when it is selected.
- It needs an integration that the provider supports. OmaTerm does not scrape pages or use the session of the browser.
- An embedded Assistant is a separate experiment. Custom Tabs stay the current implementation, and the fallback.

## Validation status

**OMA-014E:** Browser sheet sizing, resizing, sign-in and return to the terminal require device acceptance. The
build results below are from v0.5.0.

**Passed**, reported by the owner and recorded on 2026-12-31: the full Gradle regression suite, the debug APK build, and the
resolution of AndroidX Browser 1.9.0.

**Pending**, no results recorded:

- A review of the merged manifest, transitive versions and the APK size.
- Lint and the release build.
- Opening, using and closing a private conversation on a device, with a running shell, SSH and WATTS session, and with
  unsent input.
- Rotation and theme changes, with the picker, a dialog or a tab open.
- Without a browser, and with one that does not support Custom Tabs.
- TalkBack, keyboard navigation, narrow and wide screens, and all four themes.
- **Memory on the Galaxy M51**, compared with the native ChatGPT app. **No performance or memory benefit is claimed.** See
  the [evaluation plan](oma-011a-upstream-review.md#implementation-boundary-and-acceptance).
