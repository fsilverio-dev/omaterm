package com.termux.app.chatgpt;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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

    private static final String STATE_WEB = "web";
    private static final String STATE_PROJECT = "project";
    private static final String STATE_CONVERSATION = "conversation";
    private static final String STATE_VISIBLE = "visible";

    private final FragmentActivity mActivity;
    private final ViewGroup mContainer;
    private final View[] mCovered;
    private final int[] mCoveredVisibility;

    private View mPanel;
    private WebView mWebView;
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
        if (!create()) return false;
        mUrl = url;
        mProjectId = projectId;
        mConversationId = conversationId;
        setError(false);
        mWebView.loadUrl(url);
        show();
        return true;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private boolean create() {
        if (mWebView != null) return true;
        WebView webView;
        try {
            webView = new WebView(mActivity);
        } catch (RuntimeException e) {
            // There is no WebView provider, or it is being updated.
            return false;
        }

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        webView.setWebViewClient(new Client());

        mContainer.removeAllViews();
        mPanel = LayoutInflater.from(mActivity).inflate(R.layout.view_assistant, mContainer, false);
        mContainer.addView(mPanel);
        ((ViewGroup) mPanel.findViewById(R.id.assistant_web)).addView(webView,
            new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mPanel.findViewById(R.id.assistant_terminal).setOnClickListener(v -> hide());
        mPanel.findViewById(R.id.assistant_switch).setOnClickListener(v -> ChatGptPickerDialogFragment.show(mActivity));
        mPanel.findViewById(R.id.assistant_refresh).setOnClickListener(v -> refresh());
        mPanel.findViewById(R.id.assistant_browser).setOnClickListener(v ->
            ChatGptLauncher.openTab(mActivity, mProjectId, mConversationId));
        mWebView = webView;
        return true;
    }

    private void refresh() {
        // The view is gone after the renderer has stopped.
        if (mWebView == null) {
            if (mUrl != null) open(mUrl, mProjectId, mConversationId);
            return;
        }
        setError(false);
        if (mWebView.getUrl() == null) mWebView.loadUrl(mUrl);
        else mWebView.reload();
    }

    private void setError(boolean isError) {
        if (mPanel != null) mPanel.findViewById(R.id.assistant_error).setVisibility(isError ? View.VISIBLE : View.GONE);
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
        mContainer.setVisibility(View.GONE);
        for (int i = 0; i < mCovered.length; i++)
            mCovered[i].setVisibility(mCoveredVisibility[i]);
        if (mWebView != null) mWebView.onPause();
        if (mCovered.length > 0) mCovered[0].requestFocus();
    }

    /** Go back in the page, or else return to the terminal. Returns {@code false} if not shown. */
    public boolean onBackPressed() {
        if (!isShown()) return false;
        if (mWebView != null && mWebView.canGoBack()) mWebView.goBack();
        else hide();
        return true;
    }

    public void onStart() {
        if (!isEnabled(mActivity)) destroy();
        else if (isShown() && mWebView != null) mWebView.onResume();
    }

    public void onStop() {
        if (mWebView == null) return;
        mWebView.onPause();
        // Writes the sign-in to storage, without reading it.
        CookieManager.getInstance().flush();
    }

    public void saveState(@NonNull Bundle state) {
        if (mWebView == null) return;
        Bundle web = new Bundle();
        mWebView.saveState(web);
        state.putBundle(STATE_WEB, web);
        state.putString(STATE_PROJECT, mProjectId);
        state.putString(STATE_CONVERSATION, mConversationId);
        state.putBoolean(STATE_VISIBLE, isShown());
    }

    public void restoreState(@Nullable Bundle state) {
        Bundle web = state == null ? null : state.getBundle(STATE_WEB);
        if (web == null || !isEnabled(mActivity) || !create()) return;
        mProjectId = state.getString(STATE_PROJECT);
        mConversationId = state.getString(STATE_CONVERSATION);
        mUrl = ChatGptUrl.HOME;
        if (mWebView.restoreState(web) == null) mWebView.loadUrl(mUrl);
        if (state.getBoolean(STATE_VISIBLE)) show();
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

    /** Whether a page stays in the view. Everything else, including other sign-in providers, goes to the browser. */
    @VisibleForTesting
    static boolean isInAppUrl(@NonNull Uri uri) {
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getUserInfo() != null) return false;
        return host.equals("chatgpt.com") || host.equals("openai.com") || host.endsWith(".openai.com");
    }

    /** Returns whether the navigation was handled here, so that the view must not load it. */
    private boolean handleNavigation(@NonNull Uri uri) {
        if (isInAppUrl(uri)) return false;
        String scheme = uri.getScheme();
        if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
            try {
                mActivity.startActivity(ChatGptLauncher.createBrowserIntent(uri.toString()));
            } catch (ActivityNotFoundException | SecurityException e) {
                android.widget.Toast.makeText(mActivity, R.string.error_chatgpt_no_browser,
                    android.widget.Toast.LENGTH_LONG).show();
            }
        }
        return true;
    }

    private final class Client extends WebViewClient {

        /** Used before Android 7. */
        @SuppressWarnings("deprecation")
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleNavigation(Uri.parse(url));
        }

        @TargetApi(Build.VERSION_CODES.N)
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            // Frames, like those of bot checks, are part of the page.
            return request.isForMainFrame() && handleNavigation(request.getUrl());
        }

        @TargetApi(Build.VERSION_CODES.M)
        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) setError(true);
        }

        @TargetApi(Build.VERSION_CODES.O)
        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (view != mWebView) return true;
            ((ViewGroup) view.getParent()).removeView(view);
            view.destroy();
            mWebView = null;
            setError(true);
            // Handled, so that the app and its terminal sessions are not killed.
            return true;
        }

    }

}
