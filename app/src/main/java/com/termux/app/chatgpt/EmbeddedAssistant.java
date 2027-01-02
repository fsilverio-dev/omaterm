package com.termux.app.chatgpt;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;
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

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.FragmentActivity;
import androidx.appcompat.widget.PopupMenu;

import com.google.common.io.ByteStreams;
import com.termux.BuildConfig;
import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.shared.view.KeyboardUtils;

import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** An on-demand WebView workspace using Android’s platform browser identity. */
public final class EmbeddedAssistant {

    /** Implemented by the activity that can show the view. */
    public interface Host {
        @Nullable
        EmbeddedAssistant getEmbeddedAssistant();

        default void onWorkspaceChanged() {}
    }

    private static final String STATE_PROVIDER = "assistant_provider";
    private static final String STATE_PAGE = "assistant_page";
    private static final String STATE_VISIBLE = "assistant_visible";
    private static final String STATE_RESET = "assistant_saved_reset";

    private final FragmentActivity mActivity;
    private final ViewGroup mContainer;
    private final View[] mCovered;
    private final int[] mCoveredVisibility;

    private View mPanel;
    private WebView mWebView;
    private WebView mPopup;
    private Client mMainClient;
    private AssistantProvider mProvider;
    private String mLastPage;
    private boolean mTerminalKeyboardDisabled;
    private boolean mStopped;
    @Nullable private String mComposerScript;
    @Nullable private Object mComposerFocusRequest;
    private final Handler mComposerFocusHandler = new Handler(Looper.getMainLooper());
    private static boolean sResetting;
    private final SharedPreferences.OnSharedPreferenceChangeListener mSettingsListener = (prefs, key) -> {
        if (AssistantSettings.RESET.equals(key)) destroy();
    };

    /** The {@code covered} views are hidden while the assistant is shown in {@code container}. */
    public EmbeddedAssistant(@NonNull FragmentActivity activity, @NonNull ViewGroup container, @NonNull View... covered) {
        mActivity = activity;
        mContainer = container;
        mCovered = covered;
        mCoveredVisibility = new int[covered.length];
        getPreferences(activity).registerOnSharedPreferenceChangeListener(mSettingsListener);
    }

    private static SharedPreferences getPreferences(@NonNull Context context) {
        return AssistantSettings.preferences(context);
    }

    public boolean isShown() {
        return mContainer.getVisibility() == View.VISIBLE;
    }

    /** Target only the visible browser, including an attached authentication popup. */
    @Nullable
    public WebView getInputView() {
        if (!isShown()) return null;
        WebView view = mPopup != null ? mPopup : mWebView;
        return view != null && view.getParent() != null && view.isShown() ? view : null;
    }

    /** Show the provider that is already loaded, including its recovery controls. */
    boolean showLoaded() {
        if (mPanel == null) return false;
        show();
        return true;
    }

    boolean open(@NonNull AssistantProvider provider) {
        if (sResetting) return false;
        if (mProvider == provider && showLoaded()) return true;
        destroy();
        mProvider = provider;
        if (!create()) {
            mProvider = null;
            return false;
        }
        mLastPage = AssistantSettings.pageToOpen(mActivity, provider);
        loadPage(mLastPage);
        show();
        return true;
    }

    private void openInBrowser() {
        AssistantLauncher.openBrowser(mActivity, mProvider);
    }

    /** Called after confirmation to clear app WebView data and saved provider pages. */
    public static void resetWebsiteData(Context context, Runnable finished) {
        if (sResetting) return;
        sResetting = true;
        AssistantSettings.resetSavedPages(context);
        Runnable complete = () -> {
            sResetting = false;
            finished.run();
        };
        try {
            WebView cache = new WebView(context);
            try {
                cache.clearCache(true);
            } finally {
                cache.destroy();
            }
            android.webkit.WebStorage.getInstance().deleteAllData();
            CookieManager cookies = CookieManager.getInstance();
            cookies.removeAllCookies(removed -> {
                cookies.flush();
                complete.run();
            });
        } catch (RuntimeException e) {
            sResetting = false;
            android.widget.Toast.makeText(context, R.string.assistant_reset_failed,
                android.widget.Toast.LENGTH_LONG).show();
        }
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

        webView.setFocusableInTouchMode(true);
        mMainClient = configure(webView, false);
        logWebViewProvider();

        if (mPanel == null) {
            mPanel = LayoutInflater.from(mActivity).inflate(R.layout.view_assistant, mContainer, false);
            mContainer.addView(mPanel);
            mPanel.findViewById(R.id.assistant_switch).setOnClickListener(v -> AssistantPicker.show(mActivity));
            mPanel.findViewById(R.id.assistant_overflow).setOnClickListener(this::showMenu);
            mPanel.findViewById(R.id.assistant_browser).setOnClickListener(v -> openInBrowser());
        }
        ((TextView) mPanel.findViewById(R.id.assistant_title)).setText(mProvider.title);
        ((ViewGroup) mPanel.findViewById(R.id.assistant_web)).addView(webView,
            new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mWebView = webView;
        return true;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private Client configure(WebView webView, boolean popup) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(!popup);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, popup);
        Client client = new Client(popup);
        webView.setWebViewClient(client);
        webView.setWebChromeClient(new Chrome(client));
        return client;
    }

    // Adapted from WebGPT PopupManager.kt (MIT, see docs/chatgpt.md).
    private final class Chrome extends WebChromeClient {
        private final Client client;

        Chrome(Client client) {
            this.client = client;
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            diagnostic("popup requested", null);
            if (view != mWebView || !isShown() || resultMsg == null ||
                !(resultMsg.obj instanceof WebView.WebViewTransport)) {
                diagnostic("popup rejected: inactive or invalid transport", null);
                return false;
            }
            if (mPopup != null || !isUserGesture) {
                diagnostic(mPopup != null ? "popup rejected: child already open" : "popup rejected: no gesture", null);
                return false;
            }
            WebView popup;
            try {
                popup = new WebView(mActivity);
                configure(popup, true);
            } catch (RuntimeException e) {
                showError(R.string.assistant_sign_in_blocked);
                return false;
            }
            cancelComposerFocus();
            mPopup = popup;
            if (isShown()) notifyWorkspaceChanged();
            ((WebView.WebViewTransport) resultMsg.obj).setWebView(popup);
            diagnostic("popup accepted", null);
            resultMsg.sendToTarget();
            return true;
        }

        @Override
        public void onCloseWindow(WebView window) {
            if (window != mPopup || !client.popup) return;
            if (!client.failed && client.inSignIn) resumeAfterSignIn();
            else dismissPopup();
        }
    }

    private void attachPopup(WebView popup) {
        if (popup != mPopup || popup.getParent() != null) return;
        ViewGroup frame = mPanel.findViewById(R.id.assistant_web);
        frame.addView(popup, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        mWebView.setVisibility(View.INVISIBLE);
        if (isShown()) popup.requestFocus();
        else popup.onPause();
    }

    private void resumeAfterSignIn() {
        closePopup();
        diagnostic("parent resumes after popup completion", null);
        if (mWebView != null) loadPage(mLastPage != null ? mLastPage : mProvider.home);
    }

    private void dismissPopup() {
        closePopup();
        if (needsRecovery()) recoverHome();
    }

    private boolean needsRecovery() {
        return mWebView == null || mMainClient.failed || mMainClient.inSignIn || isAuthPage(mWebView.getUrl());
    }

    private void loadPage(String page) {
        mMainClient.beginNavigation(page);
        mMainClient.inSignIn = false;
        mMainClient.clearHistoryOnFinish = false;
        hideError();
        mWebView.loadUrl(page);
    }

    private void recoverHome() {
        diagnostic("parent recovers to home", null);
        if (create()) {
            loadPage(mProvider.home);
            mMainClient.clearHistoryOnFinish = true;
        }
    }

    private void closePopup() {
        WebView popup = mPopup;
        if (popup == null) return;
        mPopup = null;
        if (isShown()) notifyWorkspaceChanged();
        diagnostic("popup closed", null);
        dispose(popup);
        CookieManager.getInstance().flush();
        if (mWebView != null) {
            mWebView.setVisibility(View.VISIBLE);
            if (isShown()) mWebView.requestFocus();
        }
    }

    private static void dispose(WebView view) {
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        // Chromium can still be on the callback stack.
        new Handler(Looper.getMainLooper()).post(view::destroy);
    }

    void refresh() {
        closePopup();
        if (needsRecovery()) recoverHome();
        else if (mWebView.getUrl() == null) loadPage(mProvider.home);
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

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(mActivity, anchor);
        menu.setForceShowIcon(true);
        addMenuAction(menu, R.string.assistant_action_refresh, R.drawable.ic_assistant_refresh, this::refresh);
        addMenuAction(menu, R.string.assistant_action_back, R.drawable.ic_assistant_back, this::onBackPressed);
        addMenuAction(menu, R.string.assistant_action_home, R.drawable.ic_assistant_home, () -> {
            closePopup();
            if (needsRecovery()) recoverHome();
            else loadPage(mProvider.home);
        });
        addMenuAction(menu, R.string.assistant_action_browser, R.drawable.ic_assistant_browser, this::openInBrowser);
        addMenuAction(menu, R.string.assistant_action_settings, R.drawable.ic_action_settings, () ->
            mActivity.startActivity(SettingsActivity.newInstance(mActivity, SettingsActivity.PAGE_CHATGPT)));
        menu.show();
    }

    private static void addMenuAction(PopupMenu menu, @StringRes int title, @DrawableRes int icon, Runnable action) {
        menu.getMenu().add(title).setIcon(icon).setOnMenuItemClickListener(item -> {
            action.run();
            return true;
        });
    }

    /** Keep terminal keyboard preferences for when the window returns to the terminal. */
    public boolean deferTerminalKeyboardState(boolean disabled) {
        if (!isShown()) return false;
        mTerminalKeyboardDisabled = disabled;
        return true;
    }

    private void notifyWorkspaceChanged() {
        if (mActivity instanceof Host) ((Host) mActivity).onWorkspaceChanged();
    }

    private void cancelComposerFocus() {
        mComposerFocusRequest = null;
        mComposerFocusHandler.removeCallbacksAndMessages(null);
    }

    private void show() {
        if (!isShown()) {
            mTerminalKeyboardDisabled = KeyboardUtils.areDisableSoftKeyboardFlagsSet(mActivity);
            if (mTerminalKeyboardDisabled) KeyboardUtils.clearDisableSoftKeyboardFlags(mActivity);
            for (int i = 0; i < mCovered.length; i++) {
                mCoveredVisibility[i] = mCovered[i].getVisibility();
                if (mCoveredVisibility[i] == View.VISIBLE) mCovered[i].setVisibility(View.INVISIBLE);
            }
            mContainer.setVisibility(View.VISIBLE);
            notifyWorkspaceChanged();
        }
        if (mWebView != null) {
            mWebView.onResume();
            if (mPopup != null) {
                mPopup.onResume();
                if (mPopup.getParent() != null) mPopup.requestFocus();
            } else {
                mWebView.requestFocus();
                focusComposer();
            }
        }
    }

    private void focusComposer() {
        cancelComposerFocus();
        WebView view = mWebView;
        if (mStopped || view == null || mMainClient == null || !mMainClient.finishedSitePage ||
            mMainClient.failed || mMainClient.inSignIn || view != getInputView()) return;
        String url = view.getUrl();
        if (mProvider.restorablePage(url) == null) return;
        if (mComposerScript == null) {
            try (InputStream input = mActivity.getResources().openRawResource(R.raw.assistant_focus_composer)) {
                mComposerScript = new String(ByteStreams.toByteArray(input), StandardCharsets.UTF_8);
            } catch (IOException e) {
                Log.w("OmaAssistant", "Could not load the composer focus script", e);
                return;
            }
        }
        Object request = new Object();
        mComposerFocusRequest = request;
        String script = mComposerScript.trim() + "(" + JSONObject.quote(url) + ", " +
            JSONObject.quote(mProvider.name()) + ")";
        tryComposerFocus(view, request, script, 8);
    }

    private void tryComposerFocus(WebView view, Object request, String script, int remaining) {
        if (request != mComposerFocusRequest || view != getInputView() || !view.hasFocus()) return;
        // Evaluate without a touch or an IME request. Some pages mount their composer after onPageFinished.
        view.evaluateJavascript(script, result -> {
            if ("false".equals(result) && remaining > 1 && request == mComposerFocusRequest)
                mComposerFocusHandler.postDelayed(() -> tryComposerFocus(view, request, script, remaining - 1), 300);
        });
    }

    /** Return to the terminal. The page stays loaded. */
    public void hide() {
        cancelComposerFocus();
        if (!isShown()) return;
        if (mTerminalKeyboardDisabled) KeyboardUtils.disableSoftKeyboard(mActivity, mContainer);
        mContainer.setVisibility(View.GONE);
        notifyWorkspaceChanged();
        if (mPopup != null) mPopup.onPause();
        for (int i = 0; i < mCovered.length; i++)
            mCovered[i].setVisibility(mCoveredVisibility[i]);
        if (mWebView != null) mWebView.onPause();
        if (mCovered.length > 0) mCovered[0].requestFocus();
    }

    /** Go back in the page, or else return to the terminal. Returns {@code false} if not shown. */
    public boolean onBackPressed() {
        if (!isShown()) return false;
        if (mPopup != null) dismissPopup();
        else if (needsRecovery()) recoverHome();
        else if (mWebView.canGoBack()) mWebView.goBack();
        else hide();
        return true;
    }

    public void onStart() {
        mStopped = false;
        if (mWebView == null || !isShown()) return;
        mWebView.onResume();
        if (mPopup != null) mPopup.onResume();
        else focusComposer();
    }

    public void onStop() {
        mStopped = true;
        cancelComposerFocus();
        if (mWebView == null) return;
        mWebView.onPause();
        if (mPopup != null) mPopup.onPause();
        // Writes the sign-in to storage, without reading it.
        CookieManager.getInstance().flush();
    }

    public void saveState(@NonNull Bundle state) {
        if (mProvider == null) return;
        state.putString(STATE_PROVIDER, mProvider.name());
        if (AssistantSettings.continuesSession(mActivity)) state.putString(STATE_PAGE, mLastPage);
        state.putBoolean(STATE_VISIBLE, isShown());
        state.putLong(STATE_RESET, getPreferences(mActivity).getLong(AssistantSettings.RESET, 0));
    }

    public void restoreState(@Nullable Bundle state) {
        if (state == null || !state.getBoolean(STATE_VISIBLE) || sResetting ||
            state.getLong(STATE_RESET) != getPreferences(mActivity).getLong(AssistantSettings.RESET, 0)) return;
        AssistantProvider provider = AssistantProvider.fromId(state.getString(STATE_PROVIDER));
        if (provider == null) return;
        mProvider = provider;
        if (!create()) {
            mProvider = null;
            return;
        }
        String page = AssistantSettings.continuesSession(mActivity) ?
            provider.restorablePage(state.getString(STATE_PAGE)) : null;
        mLastPage = page != null ? page : AssistantSettings.pageToOpen(mActivity, provider);
        loadPage(mLastPage);
        show();
    }

    public void release() {
        getPreferences(mActivity).unregisterOnSharedPreferenceChangeListener(mSettingsListener);
        destroy();
    }

    private void destroy() {
        hide();
        closePopup();
        mContainer.removeAllViews();
        if (mWebView != null) {
            ((ViewGroup) mWebView.getParent()).removeView(mWebView);
            mWebView.destroy();
        }
        mWebView = null;
        mMainClient = null;
        mPanel = null;
        mProvider = null;
        mLastPage = null;
    }

    /**
     * Whether leaving to {@code uri} is part of a sign-in, which another browser cannot continue since it does not have
     * the cookies of this view.
     */
    @VisibleForTesting
    static boolean isExternalSignIn(@NonNull Uri uri) {
        String host = uri.getHost();
        if (host == null || !uri.isHierarchical()) return false;
        return host.equalsIgnoreCase("accounts.google.com") || host.equalsIgnoreCase("appleid.apple.com") ||
            host.equalsIgnoreCase("login.microsoftonline.com") || host.equalsIgnoreCase("login.live.com") ||
            uri.getQueryParameter("client_id") != null || uri.getQueryParameter("redirect_uri") != null;
    }

    private boolean isAuthPage(@Nullable String url) {
        return url != null && mProvider.isAuth(Uri.parse(url));
    }

    // Optional diagnostics use the platform API where available.
    @SuppressLint("WebViewApiAvailability")
    private static void logWebViewProvider() {
        if (!BuildConfig.DEBUG || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        PackageInfo provider = WebView.getCurrentWebViewPackage();
        if (provider != null) Log.d("OmaAssistant", "provider " + provider.packageName + " " + provider.versionName);
    }

    private static void diagnostic(String event, @Nullable Uri uri) {
        if (!BuildConfig.DEBUG) return;
        String host = uri == null ? null : uri.getHost();
        Log.d("OmaAssistant", event + (host != null && host.matches("[A-Za-z0-9.-]+") ? " host=" + host : ""));
    }

    private final class Client extends WebViewClient {
        private final boolean popup;
        private boolean inSignIn;
        private boolean failed;
        private boolean finishedSitePage;
        private String mainFrameUrl;
        private String editorUrl;
        private boolean clearHistoryOnFinish;

        Client(boolean popup) {
            this.popup = popup;
        }

        private boolean isCurrent(WebView view) {
            return view == (popup ? mPopup : mWebView);
        }

        private void beginNavigation(String url) {
            cancelComposerFocus();
            if (isShown()) notifyWorkspaceChanged();
            mainFrameUrl = url;
            editorUrl = url;
            finishedSitePage = false;
            failed = false;
        }

        private void observeAuthentication(String url) {
            if (!inSignIn && isAuthPage(url)) {
                inSignIn = true;
                diagnostic("sign-in started", Uri.parse(url));
            }
        }

        private boolean isSignInContext() {
            return inSignIn || (popup && mMainClient != null && mMainClient.inSignIn);
        }

        private boolean allows(Uri uri) {
            return mProvider.allows(uri, isSignInContext()) ||
                (popup && "about:blank".equals(uri.toString()));
        }

        private void showNavigationFallback() {
            failed = true;
            mMainClient.failed = true;
            if (popup && mPopup.getParent() == null) closePopup();
            diagnostic("navigation fallback", null);
            showError(R.string.assistant_sign_in_blocked);
        }

        private boolean handleNavigation(WebView view, Uri uri, boolean userGesture) {
            if (!isCurrent(view)) return true;
            if (allows(uri)) {
                diagnostic("navigation allowed", uri);
                return false;
            }
            String scheme = uri.getScheme();
            if (isSignInContext() || isAuthPage(view.getUrl()) || isExternalSignIn(uri)) {
                diagnostic("navigation blocked during sign-in", uri);
                showNavigationFallback();
            } else if (userGesture && uri.getUserInfo() == null &&
                ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                diagnostic("navigation sent to browser", uri);
                if (popup) closePopup();
                try {
                    mActivity.startActivity(AssistantLauncher.createBrowserIntent(uri.toString()));
                } catch (ActivityNotFoundException | SecurityException e) {
                    android.widget.Toast.makeText(mActivity, R.string.error_chatgpt_no_browser,
                        android.widget.Toast.LENGTH_LONG).show();
                }
            } else {
                diagnostic("navigation blocked", uri);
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
            if (!request.isForMainFrame()) return false;
            if (handleNavigation(view, request.getUrl(), request.hasGesture())) return true;
            String url = request.getUrl().toString();
            if (!url.equals(mainFrameUrl)) beginNavigation(url);
            observeAuthentication(url);
            return false;
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (!isCurrent(view) || url == null) return;
            // A later allowed navigation can succeed after an earlier failed auth step.
            beginNavigation(url);
            Uri uri = Uri.parse(url);
            // Some main-frame navigations (such as form submissions) skip the override callback.
            if (!allows(uri)) {
                diagnostic("page start blocked", uri);
                view.stopLoading();
                showNavigationFallback();
                return;
            }
            diagnostic("page started", uri);
            if (popup && !"about:blank".equals(url)) attachPopup(view);
            observeAuthentication(url);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (!isCurrent(view) || failed || url == null || !url.equals(mainFrameUrl) ||
                !url.equals(view.getUrl()) || !mProvider.isSite(Uri.parse(url)) || isAuthPage(url)) return;
            if (inSignIn && mProvider.restorablePage(url) == null) return;
            if (clearHistoryOnFinish) {
                clearHistoryOnFinish = false;
                view.clearHistory();
            }
            if (popup && inSignIn) resumeAfterSignIn();
            else if (!popup) {
                if (inSignIn && mPopup != null && isAuthPage(mPopup.getUrl())) closePopup();
                inSignIn = false;
                finishedSitePage = true;
                hideError();
                rememberPage(url);
                focusComposer();
                CookieManager.getInstance().flush();
            }
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            if (!isCurrent(view) || url == null) return;
            // History API and fragment changes can replace the editor without starting a page load.
            if (!url.equals(editorUrl) || isReload) {
                editorUrl = url;
                if (view == getInputView()) {
                    cancelComposerFocus();
                    notifyWorkspaceChanged();
                }
            }
            if (!popup && finishedSitePage && !failed && !inSignIn) rememberPage(url);
        }

        private void rememberPage(String url) {
            String page = mProvider.restorablePage(url);
            if (page != null) {
                mLastPage = page;
                AssistantSettings.rememberPage(mActivity, mProvider, page);
            }
        }

        @SuppressWarnings("deprecation")
        @Override
        public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M || !isCurrent(view) ||
                !java.util.Objects.equals(mainFrameUrl, failingUrl)) return;
            diagnostic("load error " + errorCode, failingUrl == null ? null : Uri.parse(failingUrl));
            showLoadError();
        }

        @TargetApi(Build.VERSION_CODES.M)
        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (!isCurrent(view) || !request.isForMainFrame() || !request.getUrl().toString().equals(mainFrameUrl)) return;
            diagnostic("load error " + error.getErrorCode(), request.getUrl());
            showLoadError();
        }

        @TargetApi(Build.VERSION_CODES.M)
        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
            if (!isCurrent(view) || !request.isForMainFrame() || !request.getUrl().toString().equals(mainFrameUrl)) return;
            diagnostic("HTTP error " + response.getStatusCode(), request.getUrl());
            showLoadError();
        }

        private void showLoadError() {
            failed = true;
            if (popup || isSignInContext()) {
                // A failed auth step can still redirect or close itself. Keep the live popup available.
                showNavigationFallback();
            } else showError(R.string.assistant_error);
        }

        @TargetApi(Build.VERSION_CODES.O)
        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (!isCurrent(view)) return true;
            diagnostic(popup ? "popup renderer gone" : "main renderer gone", null);
            if (popup) {
                showNavigationFallback();
                closePopup();
            } else {
                mWebView = null;
                WebView popupView = mPopup;
                mPopup = null;
                if (popupView != null) dispose(popupView);
                dispose(view);
                mMainClient = null;
                cancelComposerFocus();
                if (isShown()) notifyWorkspaceChanged();
                CookieManager.getInstance().flush();
                showError(inSignIn ? R.string.assistant_sign_in_blocked : R.string.assistant_error);
            }
            return true;
        }
    }
}
