package com.termux.app.chatgpt;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class EmbeddedAssistantTest {

    private AppCompatActivity mActivity;
    private FrameLayout mContainer;
    private View mTerminal;
    private EmbeddedAssistant mAssistant;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(ChatGptLauncherTest.TestActivity.class).setup().get();
        mContainer = new FrameLayout(mActivity);
        mContainer.setVisibility(View.GONE);
        mTerminal = new View(mActivity);
        mAssistant = new EmbeddedAssistant(mActivity, mContainer, mTerminal);
    }

    @Test
    public void testDisabledByDefault() {
        Assert.assertFalse(EmbeddedAssistant.isEnabled(mActivity));
    }

    @Test
    public void testShowAndReturnToTerminal() {
        Assert.assertFalse(mAssistant.showLoaded());
        Assert.assertTrue(mAssistant.open(ChatGptUrl.HOME, null, null));
        Assert.assertTrue(mAssistant.isShown());
        Assert.assertEquals(View.INVISIBLE, mTerminal.getVisibility());

        mAssistant.hide();
        Assert.assertFalse(mAssistant.isShown());
        Assert.assertEquals(View.VISIBLE, mTerminal.getVisibility());
        Assert.assertFalse("Back is left to the terminal", mAssistant.onBackPressed());
        Assert.assertTrue("The page is kept", mAssistant.showLoaded());
    }

    @Test
    public void testHeaderFitsNarrowScreen() {
        Assert.assertTrue(mAssistant.open(ChatGptUrl.HOME, null, null));
        ChatGptBookmarks bookmarks = new ChatGptBookmarks(mActivity);
        Assert.assertTrue(bookmarks.saveProject(null, "A very long project name that cannot possibly fit into "
            + "one line of a narrow screen", "https://chatgpt.com/g/g-p-0123abcd/project"));
        String projectId = bookmarks.getProjects().get(0).id;
        Assert.assertTrue(mAssistant.open("https://chatgpt.com/g/g-p-0123abcd/project", projectId, null));

        int width = Math.round(320 * mActivity.getResources().getDisplayMetrics().density);
        View header = mContainer.findViewById(R.id.assistant_header);
        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        header.layout(0, 0, width, header.getMeasuredHeight());

        View switcher = header.findViewById(R.id.assistant_switch);
        View refresh = header.findViewById(R.id.assistant_refresh);
        TextView title = header.findViewById(R.id.assistant_title);
        Assert.assertEquals(0, switcher.getLeft());
        Assert.assertEquals(width, refresh.getRight());
        Assert.assertTrue(switcher.getWidth() > 0 && refresh.getWidth() > 0 && title.getWidth() > 0);
        Assert.assertTrue(title.getText().toString().startsWith("A very long"));
        Assert.assertNotNull(switcher.getContentDescription());
        Assert.assertNotNull(refresh.getContentDescription());
    }

    @Test
    public void testSignInStepsAreNotSentToTheBrowser() {
        String authPage = "https://auth.openai.com/log-in";
        Assert.assertTrue(EmbeddedAssistant.isSignInStep(Uri.parse("https://example.org/"), authPage));
        Assert.assertTrue(EmbeddedAssistant.isSignInStep(
            Uri.parse("https://accounts.google.com/o/oauth2/auth"), "https://chatgpt.com/"));
        Assert.assertTrue(EmbeddedAssistant.isSignInStep(
            Uri.parse("https://sso.example.org/authorize?client_id=x"), null));
        Assert.assertFalse(EmbeddedAssistant.isSignInStep(Uri.parse("https://example.org/article"),
            "https://chatgpt.com/c/abc"));
    }

    @Test
    public void testInAppUrls() {
        for (String url : new String[]{"https://chatgpt.com/c/abc", "https://auth.openai.com/log-in"})
            Assert.assertTrue(url, EmbeddedAssistant.isInAppUrl(Uri.parse(url)));
        for (String url : new String[]{"http://chatgpt.com/", "https://chatgpt.com.example.org/",
            "https://notopenai.com/", "https://accounts.google.com/", "https://user@chatgpt.com/", "intent://x"})
            Assert.assertFalse(url, EmbeddedAssistant.isInAppUrl(Uri.parse(url)));
    }

    private FrameLayout webFrame() {
        return mContainer.findViewById(R.id.assistant_web);
    }

    private Message popupRequest(WebView parent) {
        return Message.obtain(new Handler(Looper.getMainLooper()), 0, parent.new WebViewTransport());
    }

    @Test
    public void testPopupGestureSingleChildAndDeferredBackCleanup() {
        Assert.assertTrue(mAssistant.open(ChatGptUrl.HOME, null, null));
        WebView parent = (WebView) webFrame().getChildAt(0);
        Message request = popupRequest(parent);
        Assert.assertFalse(shadowOf(parent).getWebChromeClient().onCreateWindow(parent, false, false, request));
        Assert.assertTrue(shadowOf(parent).getWebChromeClient().onCreateWindow(parent, false, true, request));
        WebView child = ((WebView.WebViewTransport) request.obj).getWebView();
        Assert.assertSame(child, webFrame().getChildAt(1));
        Assert.assertFalse(shadowOf(parent).getWebChromeClient().onCreateWindow(
            parent, false, true, popupRequest(parent)));
        Assert.assertTrue(mAssistant.onBackPressed());
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertEquals(View.VISIBLE, parent.getVisibility());
        Assert.assertFalse(shadowOf(child).wasDestroyCalled());
        shadowOf(Looper.getMainLooper()).idle();
        Assert.assertTrue(shadowOf(child).wasDestroyCalled());
        Assert.assertTrue(mAssistant.isShown());
    }

    @Test
    public void testBlockedPopupRedirectOffersBrowserWithoutForwardingOAuth() {
        mAssistant.open(ChatGptUrl.HOME, null, null);
        WebView parent = (WebView) webFrame().getChildAt(0);
        Message request = popupRequest(parent);
        shadowOf(parent).getWebChromeClient().onCreateWindow(parent, false, true, request);
        WebView child = ((WebView.WebViewTransport) request.obj).getWebView();
        String auth = "https://auth.openai.com/log-in";
        Assert.assertFalse(shadowOf(child).getWebViewClient().shouldOverrideUrlLoading(child, auth));
        shadowOf(child).getWebViewClient().onPageStarted(child, auth, null);
        Assert.assertTrue(shadowOf(child).getWebViewClient().shouldOverrideUrlLoading(child,
            "https://accounts.google.com/o/oauth2/auth?client_id=synthetic"));
        Assert.assertNull(shadowOf(mActivity).getNextStartedActivity());
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertEquals(View.VISIBLE, mContainer.findViewById(R.id.assistant_browser).getVisibility());
        TextView message = mContainer.findViewById(R.id.assistant_error_message);
        Assert.assertEquals(mActivity.getString(R.string.assistant_sign_in_blocked), message.getText());
    }

    @Test
    public void testFirstPartyPopupCompletionReturnsToParent() {
        mAssistant.open(ChatGptUrl.HOME, null, null);
        WebView parent = (WebView) webFrame().getChildAt(0);
        parent.loadUrl("https://auth.openai.com/log-in");
        Message request = popupRequest(parent);
        Assert.assertTrue(shadowOf(parent).getWebChromeClient().onCreateWindow(parent, false, true, request));
        WebView child = ((WebView.WebViewTransport) request.obj).getWebView();
        shadowOf(child).getWebViewClient().onPageStarted(child, "https://auth.openai.com/log-in", null);
        shadowOf(child).getWebViewClient().onPageFinished(child, ChatGptUrl.HOME);
        Assert.assertEquals(1, webFrame().getChildCount());
        Assert.assertEquals(ChatGptUrl.HOME, shadowOf(parent).getLastLoadedUrl());
    }

    @Test
    public void testRestoreConversationWithoutQueryOrAuthHistory() {
        EmbeddedAssistant.setEnabled(mActivity, true);
        mAssistant.open(ChatGptUrl.HOME, null, null);
        WebView parent = (WebView) webFrame().getChildAt(0);
        Assert.assertTrue(parent.getSettings().getDomStorageEnabled());
        Assert.assertTrue(CookieManager.getInstance().acceptCookie());
        String conversation = "https://chatgpt.com/c/synthetic123";
        parent.loadUrl(conversation + "?prompt=synthetic#fragment");
        Bundle state = new Bundle();
        mAssistant.saveState(state);
        mAssistant.destroy();
        mAssistant.restoreState(state);
        parent = (WebView) webFrame().getChildAt(0);
        Assert.assertEquals(conversation, shadowOf(parent).getLastLoadedUrl());
        Assert.assertTrue(mAssistant.isShown());

        parent.loadUrl("https://auth.openai.com/callback?code=synthetic");
        state = new Bundle();
        mAssistant.saveState(state);
        mAssistant.destroy();
        mAssistant.restoreState(state);
        Assert.assertEquals(ChatGptUrl.HOME,
            shadowOf((WebView) webFrame().getChildAt(0)).getLastLoadedUrl());
    }

}
