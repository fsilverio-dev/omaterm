package com.termux.app.chatgpt;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.RoboCookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;
import com.termux.shared.view.KeyboardUtils;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowCookieManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(shadows = EmbeddedAssistantTest.CookiePolicyShadow.class)
public class EmbeddedAssistantTest {

    private AppCompatActivity mActivity;
    private FrameLayout mContainer;
    private static final String AUTH = "https://auth.openai.com/log-in";
    private static final String CONVERSATION = "https://chatgpt.com/c/synthetic123";
    private TerminalView mTerminal;
    private EmbeddedAssistant mAssistant;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(AssistantLauncherTest.TestActivity.class).setup().get();
        mContainer = new FrameLayout(mActivity);
        mContainer.setVisibility(View.GONE);
        mTerminal = new TerminalView(mActivity, null);
        CookiePolicyShadow.cookies = new RecordingCookieManager();
        mAssistant = new EmbeddedAssistant(mActivity, mContainer, mTerminal);
    }

    // Robolectric 4.10 ignores third-party cookie setters.
    @Implements(CookieManager.class)
    public static class CookiePolicyShadow extends ShadowCookieManager {
        static RecordingCookieManager cookies;

        @Implementation
        protected static CookieManager getInstance() {
            return cookies;
        }
    }

    private static final class RecordingCookieManager extends RoboCookieManager {
        final Map<WebView, Boolean> policies = new IdentityHashMap<>();

        @Override
        public void removeAllCookies(ValueCallback<Boolean> callback) {
            callback.onReceiveValue(true);
        }

        @Override
        public void setAcceptThirdPartyCookies(WebView view, boolean accept) {
            policies.put(view, accept);
        }
    }

    private FrameLayout webFrame() {
        return mContainer.findViewById(R.id.assistant_web);
    }

    private WebView parent() {
        return (WebView) webFrame().getChildAt(0);
    }

    private Message popupRequest(WebView parent) {
        return Message.obtain(new Handler(Looper.getMainLooper()), 0, parent.new WebViewTransport());
    }

    private WebView openPopup(WebView view) {
        Message request = popupRequest(view);
        Assert.assertTrue(shadowOf(view).getWebChromeClient().onCreateWindow(view, false, true, request));
        return ((WebView.WebViewTransport) request.obj).getWebView();
    }

    @Test
    public void testLazySwitchAndResumePreserveTerminal() {
        TerminalSession existing = new TerminalSession("/bin/false", "/", new String[0], new String[0], null, null);
        mTerminal.attachSession(existing);
        Assert.assertFalse(mAssistant.showLoaded());
        Assert.assertTrue(mAssistant.open(AssistantProvider.CHATGPT));
        WebView old = parent();
        old.loadUrl(CONVERSATION);
        Assert.assertEquals(View.INVISIBLE, mTerminal.getVisibility());

        mAssistant.hide();
        Assert.assertEquals(View.VISIBLE, mTerminal.getVisibility());
        Assert.assertTrue(mAssistant.showLoaded());
        Assert.assertSame(old, parent());
        Assert.assertEquals(CONVERSATION, shadowOf(parent()).getLastLoadedUrl());

        Assert.assertTrue(mAssistant.open(AssistantProvider.CLAUDE));
        Assert.assertTrue(shadowOf(old).wasDestroyCalled());
        Assert.assertEquals("https://claude.ai/", shadowOf(parent()).getLastLoadedUrl());
        Assert.assertTrue(mAssistant.open(AssistantProvider.GEMINI));
        Assert.assertEquals("https://gemini.google.com/", shadowOf(parent()).getLastLoadedUrl());
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertTrue(mAssistant.onBackPressed());
        Assert.assertSame(existing, mTerminal.getCurrentSession());
        Assert.assertTrue(existing.isRunning());
    }

    @Test
    public void testAssistantDoesNotInheritTerminalImeDisableFlag() {
        KeyboardUtils.setDisableSoftKeyboardFlags(mActivity);
        mAssistant.open(AssistantProvider.CHATGPT);
        Assert.assertFalse(KeyboardUtils.areDisableSoftKeyboardFlagsSet(mActivity));
        mAssistant.hide();
        Assert.assertTrue(KeyboardUtils.areDisableSoftKeyboardFlagsSet(mActivity));

        mAssistant.showLoaded();
        Assert.assertTrue(mAssistant.deferTerminalKeyboardState(false));
        mAssistant.hide();
        Assert.assertFalse(KeyboardUtils.areDisableSoftKeyboardFlagsSet(mActivity));
    }

    @Test
    public void testThemedHeaderAtNarrowAndWideWidths() {
        mAssistant.open(AssistantProvider.GEMINI);
        View header = mContainer.findViewById(R.id.assistant_header);
        for (int dp : new int[]{320, 840}) {
            int width = Math.round(dp * mActivity.getResources().getDisplayMetrics().density);
            header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            header.layout(0, 0, width, header.getMeasuredHeight());
            View switcher = header.findViewById(R.id.assistant_switch);
            View menu = header.findViewById(R.id.assistant_overflow);
            TextView title = header.findViewById(R.id.assistant_title);
            Assert.assertTrue(switcher.isFocusable());
            Assert.assertTrue(menu.isFocusable());
            Assert.assertNotNull(switcher.getContentDescription());
            Assert.assertNotNull(menu.getContentDescription());
            Assert.assertEquals(width, menu.getRight());
            Assert.assertTrue(title.getWidth() > 0);
            Assert.assertEquals("Google Gemini", title.getText().toString());
        }
    }

    @Test
    public void testPopupPolicyCompletionAndStaleCallbacks() {
        AssistantSettings.preferences(mActivity).edit().putBoolean("automatic_auth_popups", true).apply();
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        finishNavigation(parent, AUTH);
        Assert.assertFalse(parent.getSettings().getJavaScriptCanOpenWindowsAutomatically());
        Assert.assertFalse(shadowOf(parent).getWebChromeClient().onCreateWindow(
            parent, false, false, popupRequest(parent)));
        finishNavigation(parent, CONVERSATION);
        WebView child = openPopup(parent);
        Assert.assertEquals(1, webFrame().getChildCount());
        startAuthentication(child);
        Assert.assertSame(child, webFrame().getChildAt(1));
        Assert.assertEquals(Boolean.FALSE, CookiePolicyShadow.cookies.policies.get(parent));
        Assert.assertEquals(Boolean.TRUE, CookiePolicyShadow.cookies.policies.get(child));
        Assert.assertTrue(child.getSettings().getDomStorageEnabled());
        Assert.assertFalse(shadowOf(parent).getWebChromeClient().onCreateWindow(
            parent, false, true, popupRequest(parent)));
        WebViewClient popupClient = shadowOf(child).getWebViewClient();
        Assert.assertFalse(popupClient.shouldOverrideUrlLoading(child, "https://accounts.google.com/o/oauth2/auth"));
        Assert.assertFalse(popupClient.shouldOverrideUrlLoading(child, "https://accounts.youtube.com/"));
        finishNavigation(child, AssistantProvider.CHATGPT.home);
        Assert.assertEquals(CONVERSATION, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertEquals(View.VISIBLE, parent.getVisibility());
        Assert.assertFalse(shadowOf(child).wasDestroyCalled());
        popupClient.onPageFinished(child, AssistantProvider.CHATGPT.home);
        shadowOf(Looper.getMainLooper()).idle();
        Assert.assertTrue(shadowOf(child).wasDestroyCalled());
    }

    @Test
    public void testScriptClosedAuthPopupRestoresParent() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        startAuthentication(parent);
        WebView child = openPopup(parent);
        startAuthentication(child);
        shadowOf(child).getWebChromeClient().onCloseWindow(child);
        Assert.assertEquals(AssistantProvider.CHATGPT.home, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(1, webFrame().getChildCount());
    }

    @Test
    public void testUnsupportedAuthenticationNeverForwardsRedirect() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        WebView child = openPopup(parent);
        startAuthentication(child);
        Assert.assertTrue(shadowOf(child).getWebViewClient().shouldOverrideUrlLoading(child,
            "https://login.microsoftonline.com/auth?client_id=synthetic"));
        Assert.assertTrue(((AssistantLauncherTest.TestActivity) mActivity).mStarted.isEmpty());
        Assert.assertEquals(2, webFrame().getChildCount());
        TextView message = mContainer.findViewById(R.id.assistant_error_message);
        Assert.assertEquals(mActivity.getString(R.string.assistant_sign_in_blocked), message.getText());
        mContainer.findViewById(R.id.assistant_browser).performClick();
        Assert.assertEquals(AssistantProvider.CHATGPT.home,
            ((AssistantLauncherTest.TestActivity) mActivity).mStarted.get(0).getDataString());
        mAssistant.refresh();
        Assert.assertEquals(AssistantProvider.CHATGPT.home, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(View.GONE, mContainer.findViewById(R.id.assistant_error).getVisibility());
    }

    @Test
    public void testHttpAndRendererFailureRecoverOnlyOnRequest() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        startAuthentication(parent);
        WebViewClient client = shadowOf(parent).getWebViewClient();
        failAuthentication(parent, client);
        Assert.assertEquals(AUTH, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(View.VISIBLE, mContainer.findViewById(R.id.assistant_error).getVisibility());
        mAssistant.refresh();
        Assert.assertEquals(AssistantProvider.CHATGPT.home, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(0, shadowOf(parent).getReloadInvocations());
        Assert.assertTrue(client.onRenderProcessGone(parent, null));
        Assert.assertEquals(0, webFrame().getChildCount());
        shadowOf(Looper.getMainLooper()).idle();
        Assert.assertTrue(shadowOf(parent).wasDestroyCalled());
        mAssistant.refresh();
        Assert.assertEquals(AssistantProvider.CHATGPT.home, shadowOf(parent()).getLastLoadedUrl());
    }

    @Test
    public void testPopupErrorCanRecoverAfterRealFirstPartyReturn() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        finishNavigation(parent, CONVERSATION);
        WebView child = openPopup(parent);
        startAuthentication(child);
        WebViewClient client = shadowOf(child).getWebViewClient();
        failAuthentication(child, client);
        Assert.assertEquals(2, webFrame().getChildCount());
        Assert.assertEquals(View.VISIBLE, mContainer.findViewById(R.id.assistant_error).getVisibility());

        // A stale finish, an activity return, and a callback URL are insufficient completion evidence.
        client.onPageFinished(child, AssistantProvider.CHATGPT.home);
        mAssistant.onStop();
        mAssistant.onStart();
        finishNavigation(child, AssistantProvider.CHATGPT.home + "?code=synthetic&state=synthetic");
        Assert.assertEquals(2, webFrame().getChildCount());

        finishNavigation(child, AssistantProvider.CHATGPT.home);
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertEquals(CONVERSATION, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(View.GONE, mContainer.findViewById(R.id.assistant_error).getVisibility());
    }

    @Test
    public void testMainFrameErrorDoesNotPoisonLaterReturn() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        startAuthentication(parent);
        WebViewClient client = shadowOf(parent).getWebViewClient();
        failAuthentication(parent, client);
        client.onPageFinished(parent, AUTH);
        Assert.assertEquals(View.VISIBLE, mContainer.findViewById(R.id.assistant_error).getVisibility());

        parent.loadUrl(CONVERSATION);
        client.onPageStarted(parent, CONVERSATION, null);
        failAuthentication(parent, client); // Late error from the earlier auth hop.
        client.onPageFinished(parent, CONVERSATION);
        Assert.assertEquals(View.GONE, mContainer.findViewById(R.id.assistant_error).getVisibility());
        Assert.assertEquals(CONVERSATION, AssistantSettings.pageToOpen(mActivity, AssistantProvider.CHATGPT));
    }

    @Test
    public void testParentReturningFromAuthClosesVerificationPopup() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        startAuthentication(parent);
        WebView popup = openPopup(parent);
        startAuthentication(popup);
        failAuthentication(popup, shadowOf(popup).getWebViewClient());
        Assert.assertEquals(2, webFrame().getChildCount());

        finishNavigation(parent, CONVERSATION);
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertEquals(CONVERSATION, shadowOf(parent).getLastLoadedUrl());
        Assert.assertEquals(View.GONE, mContainer.findViewById(R.id.assistant_error).getVisibility());
    }

    @Test
    public void testContinueSessionAcrossProvidersAndColdOpen() {
        String[] pages = {CONVERSATION, "https://claude.ai/project/claude_proj_synthetic123",
            "https://gemini.google.com/app/synthetic123"};
        AssistantProvider[] providers = AssistantProvider.values();
        for (int i = 0; i < providers.length; i++) {
            mAssistant.open(providers[i]);
            finishNavigation(parent(), providers[i].home);
            shadowOf(parent()).getWebViewClient().doUpdateVisitedHistory(parent(),
                pages[i] + "?prompt=discard#fragment", false);
            finishNavigation(parent(), providers[i].home);
        }
        for (int i = 0; i < providers.length; i++) {
            mAssistant.open(providers[i]);
            Assert.assertEquals(pages[i], shadowOf(parent()).getLastLoadedUrl());
            Assert.assertEquals(1, webFrame().getChildCount());
        }
        mAssistant.release();
        mAssistant = new EmbeddedAssistant(mActivity, mContainer, mTerminal);
        mAssistant.open(AssistantProvider.CLAUDE);
        Assert.assertEquals(pages[1], shadowOf(parent()).getLastLoadedUrl());

        AssistantSettings.preferences(mActivity).edit().putBoolean(AssistantSettings.CONTINUE_SESSION, false).apply();
        mAssistant.open(AssistantProvider.CHATGPT);
        Assert.assertEquals(AssistantProvider.CHATGPT.home, shadowOf(parent()).getLastLoadedUrl());
    }

    @Test
    public void testComposerFocusOnLoadAndReturnWithoutRequestingIme() {
        mActivity.setContentView(mContainer);
        InputMethodManager ime = (InputMethodManager) mActivity.getSystemService(Context.INPUT_METHOD_SERVICE);
        for (AssistantProvider provider : AssistantProvider.values()) {
            Assert.assertTrue(mAssistant.open(provider));
            WebView view = parent();
            Assert.assertNull(shadowOf(view).getLastEvaluatedJavascript());

            Assert.assertSame(view, mAssistant.getInputView());
            supplyWebViewFocus(view);
            finishNavigation(view, provider.home);
            String script = shadowOf(view).getLastEvaluatedJavascript();
            Assert.assertNotNull(provider.name(), script);
            Assert.assertTrue(script.contains(provider.name()));
            ValueCallback<String> first = shadowOf(view).getLastEvaluatedJavascriptCallback();
            mAssistant.hide();
            Assert.assertTrue(mAssistant.showLoaded());
            Assert.assertSame(view, parent());
            Assert.assertEquals(provider.home, view.getUrl());
            supplyWebViewFocus(view);
            mAssistant.onStart();
            Assert.assertNotSame(first, shadowOf(view).getLastEvaluatedJavascriptCallback());
            Assert.assertFalse(shadowOf(ime).isSoftInputVisible());
        }
    }

    @Test
    public void testComposerFocusSkipsSignInAndCancelsRetryWhenHidden() {
        mActivity.setContentView(mContainer);
        mAssistant.open(AssistantProvider.CHATGPT);
        ShadowLooper.idleMainLooper();
        WebView view = parent();
        Assert.assertSame(view, mAssistant.getInputView());
        supplyWebViewFocus(view);
        finishNavigation(view, AUTH);
        Assert.assertNull(shadowOf(view).getLastEvaluatedJavascript());

        finishNavigation(view, CONVERSATION);
        ValueCallback<String> pending = shadowOf(view).getLastEvaluatedJavascriptCallback();
        Assert.assertNotNull(pending);
        pending.onReceiveValue("false");
        ShadowLooper.idleMainLooper(301, TimeUnit.MILLISECONDS);
        Assert.assertSame(view, mAssistant.getInputView());
        Assert.assertTrue(view.hasFocus());
        Assert.assertNotSame(pending, shadowOf(view).getLastEvaluatedJavascriptCallback());

        pending = shadowOf(view).getLastEvaluatedJavascriptCallback();
        pending.onReceiveValue("false");
        mAssistant.hide();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        Assert.assertSame(pending, shadowOf(view).getLastEvaluatedJavascriptCallback());
    }

    @Test
    public void testComposerRetryStopsInBackgroundAndRestartsOnReturn() {
        mActivity.setContentView(mContainer);
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView view = parent();
        supplyWebViewFocus(view);
        finishNavigation(view, CONVERSATION);
        ValueCallback<String> first = shadowOf(view).getLastEvaluatedJavascriptCallback();
        Assert.assertNotNull(first);
        first.onReceiveValue("false");

        mAssistant.onStop();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        Assert.assertSame(first, shadowOf(view).getLastEvaluatedJavascriptCallback());

        supplyWebViewFocus(view);
        mAssistant.onStart();
        Assert.assertNotSame(first, shadowOf(view).getLastEvaluatedJavascriptCallback());
    }

    private static void supplyWebViewFocus(WebView view) {
        // Robolectric supplies a stub WebView without a renderer to establish Android focus.
        int focused = ReflectionHelpers.getStaticField(View.class, "PFLAG_FOCUSED");
        int flags = ReflectionHelpers.getField(view, "mPrivateFlags");
        ReflectionHelpers.setField(view, "mPrivateFlags", flags | focused);
        Assert.assertTrue(view.hasFocus());
    }

    private void finishNavigation(WebView view, String url) {
        view.loadUrl(url);
        WebViewClient client = shadowOf(view).getWebViewClient();
        client.onPageStarted(view, url, null);
        client.onPageFinished(view, url);
    }

    private void startAuthentication(WebView view) {
        view.loadUrl(AUTH);
        shadowOf(view).getWebViewClient().onPageStarted(view, AUTH, null);
    }

    private void failAuthentication(WebView view, WebViewClient client) {
        WebResourceRequest request = new WebResourceRequest() {
            @Override public Uri getUrl() { return Uri.parse(AUTH); }
            @Override public boolean isForMainFrame() { return true; }
            @Override public boolean isRedirect() { return false; }
            @Override public boolean hasGesture() { return false; }
            @Override public String getMethod() { return "GET"; }
            @Override public Map<String, String> getRequestHeaders() { return Collections.emptyMap(); }
        };
        client.onReceivedHttpError(view, request,
            new WebResourceResponse("text/html", "UTF-8", 403, "Forbidden", Collections.emptyMap(), null));
    }

    @Test
    public void testRestoreUsesSafeProviderPageAndDropsAuthHistory() {
        mAssistant.open(AssistantProvider.CHATGPT);
        WebView parent = parent();
        Assert.assertTrue(CookieManager.getInstance().acceptCookie());
        finishNavigation(parent, CONVERSATION + "?prompt=synthetic#fragment");
        startAuthentication(parent);
        Bundle state = new Bundle();
        mAssistant.saveState(state);
        mAssistant.release();
        mAssistant = new EmbeddedAssistant(mActivity, mContainer, mTerminal);
        mAssistant.restoreState(state);
        Assert.assertEquals(CONVERSATION, shadowOf(parent()).getLastLoadedUrl());
    }

    @Test
    public void testResetInvalidatesLoadedAndSavedWorkspace() {
        ChatGptBookmarks archive = new ChatGptBookmarks(mActivity);
        Assert.assertTrue(archive.saveProject(null, "Archived",
            "https://chatgpt.com/g/g-p-0123abcd/project"));
        mAssistant.open(AssistantProvider.CLAUDE);
        WebView parent = parent();
        finishNavigation(parent, "https://claude.ai/chat/synthetic-123");
        AssistantSettings.rememberPage(mActivity, AssistantProvider.CHATGPT, CONVERSATION);
        AssistantSettings.rememberPage(mActivity, AssistantProvider.GEMINI, "https://gemini.google.com/app/synthetic");
        Bundle state = new Bundle();
        mAssistant.saveState(state);
        java.util.concurrent.atomic.AtomicBoolean finished = new java.util.concurrent.atomic.AtomicBoolean();
        EmbeddedAssistant.resetWebsiteData(mActivity, () -> finished.set(true));
        Assert.assertTrue(finished.get());
        Assert.assertEquals("Archived", new ChatGptBookmarks(mActivity).getProjects().get(0).name);
        for (AssistantProvider provider : AssistantProvider.values())
            Assert.assertEquals(provider.home, AssistantSettings.pageToOpen(mActivity, provider));
        Assert.assertTrue(shadowOf(parent).wasDestroyCalled());
        mAssistant.restoreState(state);
        Assert.assertFalse(mAssistant.showLoaded());
    }
}
