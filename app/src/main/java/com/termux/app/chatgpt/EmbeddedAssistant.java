package com.termux.app.chatgpt;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.FragmentActivity;

import com.termux.R;

/**
 * An optional and experimental view of ChatGPT above the shortcut bar, which is off by default. It is an ordinary
 * {@link WebView}: the page is not read or changed, there is no script or bridge, and the user agent is not altered.
 * Custom Tabs remain available from its header. Check docs/chatgpt.md.
 */
public final class EmbeddedAssistant {

    /** Implemented by the activity that can show the view. */
    public interface Host {
        @Nullable
        EmbeddedAssistant getEmbeddedAssistant();
    }

    private static final String PREFERENCES_NAME = "omaterm_assistant_view";
    private static final String KEY_ENABLED = "embedded";
    private static final String KEY_PARTIAL_TAB = "partial_tab";

    private static final String STATE_WEB = "web"; // Legacy state marker
    private static final String STATE_PAGE = "assistant_page";
    private static final String STATE_PROJECT = "project";
    private static final String STATE_CONVERSATION = "conversation";
    private static final String STATE_VISIBLE = "visible";

    private final FragmentActivity mActivity;
    private final ViewGroup mContainer;
    private final View[] mCovered;
    private final int[] mCoveredVisibility;

    private View mPanel;
    private WebView mWebView;
    private WebView mPopup;
    private String mUrl;
    private String mProjectId;
    private String mConversationId;

    /** The {@code covered} views are hidden while the assistant is shown in {@code container}. */
    public EmbeddedAssistant(@NonNull FragmentActivity activity, @NonNull ViewGroup container, @NonNull View... covered) {
        mActivity = activity;
        mContainer = container;
        mCovered = covered;
        mCoveredVisibility = new int[covered.length];
    }

    private static SharedPreferences getPreferences(@NonNull Context context) {
        return context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(@NonNull Context context) {
        return getPreferences(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(@NonNull Context context, boolean enabled) {
        getPreferences(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static boolean isPartialTabEnabled(@NonNull Context context) {
        return getPreferences(context).getBoolean(KEY_PARTIAL_TAB, false);
    }

    public static void setPartialTabEnabled(@NonNull Context context, boolean enabled) {
        getPreferences(context).edit().putBoolean(KEY_PARTIAL_TAB, enabled).apply();
    }

    public boolean isShown() {
        return mContainer.getVisibility() == View.VISIBLE;
    }

    /** Show the page that is already loaded. Returns {@code false} if there is none. */
    boolean showLoaded() {
        if (mWebView == null) return false;
        show();
        return true;
    }

    /** Load {@code url} and show it. Returns {@code false} if there is no usable WebView. */
    boolean open(@NonNull String url, @Nullable String projectId, @Nullable String conversationId) {
        closePopup();
        boolean alreadyLoaded = mWebView != null && url.equals(mUrl);
        if (!create()) return false;
        mUrl = url;
        mProjectId = projectId;
        mConversationId = conversationId;
        if (alreadyLoaded) {
            updateTitle(mWebView.getUrl());
            return showLoaded();
        }
        hideError();
        updateTitle(url);
        mWebView.loadUrl(url);
        show();
        return true;
    }

    /** Open what is shown here in the browser. The address of the page is not used, since it may be one of a sign-in. */
    void openInBrowser() {
        ChatGptLauncher.openTabOrHome(mActivity, mProjectId, mConversationId);
    }

    private boolean create() {
        if (mWebView != null) return true;
        WebView webView;
        try {
            webView = new WebView(mActivity);
        } catch (RuntimeException e) {
            // There is no WebView provider, or it is being updated.
            return false;
        }

        configure(webView, false);

        mContainer.removeAllViews();
        mPanel = LayoutInflater.from(mActivity).inflate(R.layout.view_assistant, mContainer, false);
        mContainer.addView(mPanel);
        ((ViewGroup) mPanel.findViewById(R.id.assistant_web)).addView(webView,
            new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mPanel.findViewById(R.id.assistant_switch).setOnClickListener(v -> ChatGptPickerDialogFragment.show(mActivity));
        mPanel.findViewById(R.id.assistant_refresh).setOnClickListener(v -> refresh());
        mPanel.findViewById(R.id.assistant_browser).setOnClickListener(v -> openInBrowser());
        mWebView = webView;
        return true;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configure(WebView webView, boolean popup) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportMultipleWindows(!popup);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, false);
        Client client = new Client(popup);
        webView.setWebViewClient(client);
        webView.setWebChromeClient(new Chrome(client));
    }

    // Adapted from WebGPT PopupManager.kt (MIT, see docs/chatgpt.md).
    private final class Chrome extends WebChromeClient {
        private final Client client;

        Chrome(Client client) {
            this.client = client;
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            if (view != mWebView || mPopup != null || !isShown() || !isUserGesture ||
                !(resultMsg.obj instanceof WebView.WebViewTransport)) return false;
            WebView popup = new WebView(mActivity);
            configure(popup, true);
            mPopup = popup;
            ViewGroup frame = mPanel.findViewById(R.id.assistant_web);
            frame.addView(popup, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
            mWebView.setVisibility(View.INVISIBLE);
            popup.requestFocus();
            ((WebView.WebViewTransport) resultMsg.obj).setWebView(popup);
            resultMsg.sendToTarget();
            return true;
        }

        @Override
        public void onCloseWindow(WebView window) {
            if (window != mPopup || !client.popup) return;
            closePopup();
            if (client.inSignIn) resumeAfterSignIn();
        }
    }

    private void resumeAfterSignIn() {
        CookieManager.getInstance().flush();
        mWebView.loadUrl(mUrl);
    }

    private void closePopup() {
        WebView popup = mPopup;
        if (popup == null) return;
        mPopup = null;
        dispose(popup);
        mWebView.setVisibility(View.VISIBLE);
        if (isShown()) mWebView.requestFocus();
    }

    private static void dispose(WebView view) {
        ((ViewGroup) view.getParent()).removeView(view);
        // Chromium can still be on the callback stack.
        new Handler(Looper.getMainLooper()).post(view::destroy);
    }

    private void refresh() {
        closePopup();
        // The view is gone after the renderer has stopped.
        if (mWebView == null) {
            if (mUrl != null) open(mUrl, mProjectId, mConversationId);
            return;
        }
        hideError();
        if (mWebView.getUrl() == null) mWebView.loadUrl(mUrl);
        else mWebView.reload();
    }

    private void showError(@StringRes int message) {
        if (mPanel == null) return;
        ((TextView) mPanel.findViewById(R.id.assistant_error_message)).setText(message);
        mPanel.findViewById(R.id.assistant_error).setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (mPanel != null) mPanel.findViewById(R.id.assistant_error).setVisibility(View.GONE);
    }

    /** Show the name of the bookmark, but only while its page is shown. */
    private void updateTitle(@Nullable String url) {
        if (mPanel == null) return;
        String title = null;
        boolean isOpened = url != null && mUrl != null && (url.equals(mUrl) ||
            mUrl.equals(ChatGptUrl.parseConversation(url)) || mUrl.equals(ChatGptUrl.parseProject(url)));
        ChatGptProject project = isOpened && mProjectId != null ?
            new ChatGptBookmarks(mActivity).getProject(mProjectId) : null;
        if (project != null) {
            ChatGptConversation conversation = project.getConversation(mConversationId);
            title = conversation != null ? conversation.name : project.name;
        }
        ((TextView) mPanel.findViewById(R.id.assistant_title))
            .setText(title != null ? title : mActivity.getString(R.string.shortcut_assistant));
    }

    private void show() {
        if (!isShown()) {
            for (int i = 0; i < mCovered.length; i++) {
                mCoveredVisibility[i] = mCovered[i].getVisibility();
                if (mCoveredVisibility[i] == View.VISIBLE) mCovered[i].setVisibility(View.INVISIBLE);
            }
            mContainer.setVisibility(View.VISIBLE);
        }
        if (mWebView != null) {
            mWebView.onResume();
            mWebView.requestFocus();
        }
    }

    /** Return to the terminal. The page stays loaded. */
    public void hide() {
        if (!isShown()) return;
        closePopup();
        mContainer.setVisibility(View.GONE);
        for (int i = 0; i < mCovered.length; i++)
            mCovered[i].setVisibility(mCoveredVisibility[i]);
        if (mWebView != null) mWebView.onPause();
        if (mCovered.length > 0) mCovered[0].requestFocus();
    }

    /** Go back in the page, or else return to the terminal. Returns {@code false} if not shown. */
    public boolean onBackPressed() {
        if (!isShown()) return false;
        if (mPopup != null) closePopup();
        else if (mWebView != null && mWebView.canGoBack()) mWebView.goBack();
        else hide();
        return true;
    }

    public void onStart() {
        if (!isEnabled(mActivity)) destroy();
        else if (isShown() && mWebView != null) {
            mWebView.onResume();
            if (mPopup != null) mPopup.onResume();
        }
    }

    public void onStop() {
        if (mWebView == null) return;
        mWebView.onPause();
        if (mPopup != null) mPopup.onPause();
        // Writes the sign-in to storage, without reading it.
        CookieManager.getInstance().flush();
    }

    public void saveState(@NonNull Bundle state) {
        if (mWebView == null) return;
        String page = restorablePage(mWebView.getUrl());
        state.putString(STATE_PAGE, page != null ? page : mUrl);
        state.putString(STATE_PROJECT, mProjectId);
        state.putString(STATE_CONVERSATION, mConversationId);
        state.putBoolean(STATE_VISIBLE, isShown());
    }

    public void restoreState(@Nullable Bundle state) {
        if (state == null || (!state.containsKey(STATE_PAGE) && !state.containsKey(STATE_WEB)) ||
            !isEnabled(mActivity) || !create()) return;
        mProjectId = state.getString(STATE_PROJECT);
        mConversationId = state.getString(STATE_CONVERSATION);
        String url = ChatGptLauncher.getUrl(mActivity, mProjectId, mConversationId);
        mUrl = url != null ? url : ChatGptUrl.HOME;
        String page = restorablePage(state.getString(STATE_PAGE));
        if (page == null) page = mUrl;
        mWebView.loadUrl(page);
        updateTitle(page);
        if (state.getBoolean(STATE_VISIBLE)) show();
    }

    @Nullable
    private static String restorablePage(@Nullable String url) {
        if (ChatGptUrl.HOME.equals(url)) return url;
        String conversation = ChatGptUrl.parseConversation(url);
        return conversation != null ? conversation : ChatGptUrl.parseProject(url);
    }

    public void destroy() {
        hide();
        mContainer.removeAllViews();
        if (mWebView != null) {
            ((ViewGroup) mWebView.getParent()).removeView(mWebView);
            mWebView.destroy();
        }
        mWebView = null;
        mPanel = null;
    }

    /** Whether a page stays in the view. Other destinations are handled by Client. */
    @VisibleForTesting
    static boolean isInAppUrl(@NonNull Uri uri) {
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getUserInfo() != null) return false;
        return host.equalsIgnoreCase("chatgpt.com") || host.equalsIgnoreCase("openai.com") ||
            host.toLowerCase(java.util.Locale.ROOT).endsWith(".openai.com");
    }

    /**
     * Whether leaving to {@code uri} is part of a sign-in, which another browser cannot continue since it does not have
     * the cookies of this view.
     */
    @VisibleForTesting
    static boolean isSignInStep(@NonNull Uri uri, @Nullable String currentUrl) {
        String currentHost = currentUrl == null ? null : Uri.parse(currentUrl).getHost();
        if ("auth.openai.com".equalsIgnoreCase(currentHost) || "auth0.openai.com".equalsIgnoreCase(currentHost)) return true;
        String host = uri.getHost();
        if (host == null || !uri.isHierarchical()) return false;
        return host.equalsIgnoreCase("accounts.google.com") || host.equalsIgnoreCase("appleid.apple.com") ||
            host.equalsIgnoreCase("login.microsoftonline.com") || host.equalsIgnoreCase("login.live.com") ||
            uri.getQueryParameter("client_id") != null || uri.getQueryParameter("redirect_uri") != null;
    }

    private final class Client extends WebViewClient {
        private final boolean popup;
        private boolean inSignIn;

        Client(boolean popup) {
            this.popup = popup;
        }

        private boolean isCurrent(WebView view) {
            return view == (popup ? mPopup : mWebView);
        }

        private boolean allows(Uri uri) {
            return isInAppUrl(uri) || (popup && "about:blank".equals(uri.toString()));
        }

        private void showNavigationFallback() {
            if (popup) closePopup();
            showError(R.string.assistant_sign_in_blocked);
        }

        private boolean handleNavigation(WebView view, Uri uri, boolean userGesture) {
            if (!isCurrent(view)) return true;
            if (allows(uri)) return false;
            String scheme = uri.getScheme();
            if (inSignIn || isSignInStep(uri, view.getUrl())) {
                showNavigationFallback();
            } else if (userGesture && uri.getUserInfo() == null &&
                ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                if (popup) closePopup();
                try {
                    mActivity.startActivity(ChatGptLauncher.createBrowserIntent(uri.toString()));
                } catch (ActivityNotFoundException | SecurityException e) {
                    android.widget.Toast.makeText(mActivity, R.string.error_chatgpt_no_browser,
                        android.widget.Toast.LENGTH_LONG).show();
                }
            } else {
                showNavigationFallback();
            }
            return true;
        }

        /** Used before Android 7, where the callback does not report a gesture. */
        @SuppressWarnings("deprecation")
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleNavigation(view, Uri.parse(url), true);
        }

        @TargetApi(Build.VERSION_CODES.N)
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return request.isForMainFrame() && handleNavigation(view, request.getUrl(), request.hasGesture());
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (!isCurrent(view)) return;
            Uri uri = Uri.parse(url);
            // Some main-frame navigations (such as form submissions) skip the override callback.
            if (!allows(uri)) {
                view.stopLoading();
                showNavigationFallback();
                return;
            }
            inSignIn |= isSignInStep(uri, url) ||
                ("chatgpt.com".equalsIgnoreCase(uri.getHost()) && uri.getPath() != null && uri.getPath().startsWith("/auth/"));
            hideError();
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (!isCurrent(view) || !inSignIn || restorablePage(url) == null) return;
            inSignIn = false;
            if (popup) {
                closePopup();
                resumeAfterSignIn();
            } else {
                CookieManager.getInstance().flush();
            }
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            if (!popup && isCurrent(view)) updateTitle(url);
        }

        @TargetApi(Build.VERSION_CODES.M)
        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (isCurrent(view) && request.isForMainFrame()) showLoadError();
        }

        @TargetApi(Build.VERSION_CODES.M)
        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
            if (isCurrent(view) && request.isForMainFrame() && (popup || inSignIn)) showLoadError();
        }

        private void showLoadError() {
            if (popup || inSignIn) showNavigationFallback();
            else showError(R.string.assistant_error);
        }

        @TargetApi(Build.VERSION_CODES.O)
        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (!isCurrent(view)) return true;
            closePopup();
            if (!popup) {
                dispose(view);
                mWebView = null;
            }
            showError(popup ? R.string.assistant_sign_in_blocked : R.string.assistant_error);
            return true;
        }
    }
}
