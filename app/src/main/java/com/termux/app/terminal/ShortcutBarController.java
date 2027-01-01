package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.webkit.WebView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.chatgpt.AssistantLauncher;
import com.termux.app.chatgpt.AssistantPicker;
import com.termux.app.chatgpt.EmbeddedAssistant;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Controls the OmaTerm shortcut bar shown below the terminal, and its More menu. Which actions they show is
 * decided by {@link NavigationSettings}. All actions are delegated to the {@link TermuxActivity}, and its existing
 * session and view clients.
 */
public final class ShortcutBarController {

    private static final Set<NavigationAction> WORKSPACE_SHORTCUTS = EnumSet.of(NavigationAction.WATTS,
        NavigationAction.SHELL, NavigationAction.SSH, NavigationAction.SESSIONS);
    private static final Set<NavigationAction> ASSISTANT_INPUT = EnumSet.of(NavigationAction.KEYBOARD,
        NavigationAction.PASTE, NavigationAction.ENTER);
    private static final Set<NavigationAction> GLOBAL_ACTIONS = EnumSet.of(NavigationAction.CHATGPT,
        NavigationAction.KEEP_SCREEN_ON, NavigationAction.HELP,
        NavigationAction.SETTINGS);

    private final TermuxActivity mActivity;
    private final NavigationSettings mNavigationSettings;
    private final CliLauncher mCliLauncher;
    private final SshLauncher mSshLauncher;
    private final SshRecovery mSshRecovery;
    private final Map<NavigationAction, Runnable> mHandlers = new EnumMap<>(NavigationAction.class);

    public ShortcutBarController(@NonNull TermuxActivity activity) {
        mActivity = activity;
        mNavigationSettings = new NavigationSettings(activity);
        LauncherSettings settings = new LauncherSettings(activity);
        mSshRecovery = SshRecovery.create(activity, WattsCommand.SSH_EXECUTABLE);
        mCliLauncher = new CliLauncher(activity, settings, mSshRecovery);
        mSshLauncher = new SshLauncher(activity, settings, mSshRecovery,
            host -> activity.getTermuxTerminalSessionClient().resumeSshSession(host), host ->
            activity.getTermuxTerminalSessionClient().addNewSession(WattsCommand.SSH_EXECUTABLE.getPath(),
                host.toArguments(), false, activity.getString(R.string.session_name_ssh, host)));
        addHandlers();
    }

    /** The clients and views of mActivity are not set yet, so they must only be used when an action runs. */
    private void addHandlers() {
        mHandlers.put(NavigationAction.WATTS, mCliLauncher::open);
        mHandlers.put(NavigationAction.SHELL, () ->
            mActivity.getTermuxTerminalSessionClient().openLocalShell());
        mHandlers.put(NavigationAction.SSH, mSshLauncher::open);
        mHandlers.put(NavigationAction.SESSIONS, this::toggleSessionsDrawer);
        mHandlers.put(NavigationAction.CHATGPT, () -> AssistantLauncher.openPreferred(mActivity));

        mHandlers.put(NavigationAction.RENAME_SESSION, () ->
            mActivity.getTermuxTerminalSessionClient().renameSession(mActivity.getCurrentSession()));
        mHandlers.put(NavigationAction.RECOVERY_SESSION, () ->
            mActivity.getTermuxTerminalSessionClient().addNewSession(true, null));
        mHandlers.put(NavigationAction.EXTRA_KEYS, mActivity::toggleTerminalToolbar);
        mHandlers.put(NavigationAction.KEYBOARD, () ->
            runWithWindowFocus(mActivity.getTerminalView(), () -> {
                if (visibleAssistant() == null) toggleSoftKeyboard();
            }));
        mHandlers.put(NavigationAction.COPY_TRANSCRIPT, () ->
            mActivity.getTermuxTerminalViewClient().copySessionTranscript());
        mHandlers.put(NavigationAction.PASTE, () -> mActivity.getTermuxTerminalViewClient().doPaste());
        mHandlers.put(NavigationAction.ENTER, this::sendEnter);
        mHandlers.put(NavigationAction.CLEAR, this::clearShell);

        mHandlers.put(NavigationAction.SELECT_URL, () ->
            mActivity.getTermuxTerminalViewClient().showUrlSelection());
        mHandlers.put(NavigationAction.SHARE_TRANSCRIPT, () ->
            mActivity.getTermuxTerminalViewClient().shareSessionTranscript());
        mHandlers.put(NavigationAction.AUTOFILL_USERNAME, () ->
            mActivity.getTerminalView().requestAutoFillUsername());
        mHandlers.put(NavigationAction.AUTOFILL_PASSWORD, () ->
            mActivity.getTerminalView().requestAutoFillPassword());
        mHandlers.put(NavigationAction.RESET_TERMINAL, () ->
            mActivity.onResetTerminalSession(mActivity.getCurrentSession()));
        mHandlers.put(NavigationAction.KILL_PROCESS, () ->
            mActivity.showKillSessionDialog(mActivity.getCurrentSession()));
        mHandlers.put(NavigationAction.KEEP_SCREEN_ON, mActivity::toggleKeepScreenOn);
        mHandlers.put(NavigationAction.HELP, () ->
            ActivityUtils.startActivity(mActivity, new Intent(mActivity, HelpActivity.class)));
        mHandlers.put(NavigationAction.REPORT_ISSUE, () ->
            mActivity.getTermuxTerminalViewClient().reportIssueFromTranscript());
        mHandlers.put(NavigationAction.SETTINGS, () ->
            ActivityUtils.startActivity(mActivity, new Intent(mActivity, SettingsActivity.class)));
    }

    @NonNull
    @VisibleForTesting
    public Set<NavigationAction> getHandledActions() {
        return Collections.unmodifiableSet(mHandlers.keySet());
    }

    @VisibleForTesting
    public void run(@NonNull NavigationAction action) {
        EmbeddedAssistant assistant = visibleAssistant();
        if (WORKSPACE_SHORTCUTS.contains(action)) {
            hideAssistant();
        } else if (assistant != null && !GLOBAL_ACTIONS.contains(action)) {
            if (ASSISTANT_INPUT.contains(action)) runAssistantInput(assistant, action);
            return;
        }
        Runnable handler = mHandlers.get(action);
        if (handler != null) handler.run();
    }

    private EmbeddedAssistant visibleAssistant() {
        EmbeddedAssistant assistant = mActivity.getEmbeddedAssistant();
        return assistant != null && assistant.isShown() ? assistant : null;
    }

    private void runAssistantInput(EmbeddedAssistant assistant, NavigationAction action) {
        WebView target = assistant.getInputView();
        if (target == null) return;
        runWithWindowFocus(mActivity.getWindow().getDecorView(), () -> {
            if (target != assistant.getInputView() || !target.hasFocus()) return;
            if (action == NavigationAction.KEYBOARD) {
                WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(target);
                WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(mActivity.getWindow(), target);
                if (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime()))
                    controller.hide(WindowInsetsCompat.Type.ime());
                else if (target.onCheckIsTextEditor())
                    controller.show(WindowInsetsCompat.Type.ime());
            } else if (target.onCheckIsTextEditor()) {
                if (action == NavigationAction.PASTE) {
                    InputConnection input = target.onCreateInputConnection(new EditorInfo());
                    if (input != null) input.performContextMenuAction(android.R.id.paste);
                } else {
                    long now = SystemClock.uptimeMillis();
                    target.dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0));
                    target.dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0));
                }
            }
        });
    }

    private void hideAssistant() {
        EmbeddedAssistant assistant = mActivity.getEmbeddedAssistant();
        if (assistant != null) assistant.hide();
    }


    /** Should be called when mActivity.onCreate() is called, after its clients have been set. */
    public void onCreate() {
        for (NavigationSettings.Item item : mNavigationSettings.getItems(NavigationSettings.Menu.SHORTCUT_BAR))
            mActivity.findViewById(getShortcutViewId(item.action)).setOnClickListener(v -> run(item.action));

        mActivity.findViewById(R.id.shortcut_watts).setOnLongClickListener(v -> {
            hideAssistant();
            mCliLauncher.choose();
            return true;
        });
        mActivity.findViewById(R.id.shortcut_ssh).setOnLongClickListener(v -> {
            hideAssistant();
            mSshLauncher.choose();
            return true;
        });
        mActivity.findViewById(R.id.shortcut_chatgpt).setOnLongClickListener(v -> {
            AssistantPicker.show(mActivity);
            return true;
        });
        mActivity.findViewById(R.id.shortcut_more).setOnClickListener(this::showMoreMenu);
    }

    /** Should be called when a session has ended, to check ssh again after it was installed or repaired. */
    void onSessionFinished(@NonNull ExecutionCommand command) {
        if (OpenSshInstall.isInstallSession(WattsCommand.SSH_EXECUTABLE, command)) mSshRecovery.onInstallFinished();
    }

    /** Should be called when mActivity.onStart() is called, since the settings may have been changed. */
    public void onStart() {
        updateShortcuts(mActivity.findViewById(R.id.shortcut_bar_items),
            mNavigationSettings.getItems(NavigationSettings.Menu.SHORTCUT_BAR));
    }

    @IdRes
    private static int getShortcutViewId(@NonNull NavigationAction action) {
        switch (action) {
            case WATTS: return R.id.shortcut_watts;
            case SHELL: return R.id.shortcut_shell;
            case SSH: return R.id.shortcut_ssh;
            case SESSIONS: return R.id.shortcut_sessions;
            case CHATGPT: return R.id.shortcut_chatgpt;
            default: throw new IllegalArgumentException("Not a shortcut: " + action);
        }
    }

    /** Order and show the views of {@code shortcuts}. The More button is not moved, and stays the last one. */
    @VisibleForTesting
    static void updateShortcuts(@NonNull ViewGroup container, @NonNull List<NavigationSettings.Item> shortcuts) {
        for (int i = 0; i < shortcuts.size(); i++) {
            NavigationSettings.Item shortcut = shortcuts.get(i);
            View view = container.findViewById(getShortcutViewId(shortcut.action));
            view.setVisibility(shortcut.isVisible ? View.VISIBLE : View.GONE);
            if (container.indexOfChild(view) != i) {
                container.removeView(view);
                container.addView(view, i);
            }
        }
    }



    @SuppressLint("RtlHardcoded")
    private void toggleSessionsDrawer() {
        DrawerLayout drawer = mActivity.getDrawer();
        if (drawer.isDrawerOpen(Gravity.LEFT)) {
            drawer.closeDrawers();
            return;
        }

        // The drawer is locked while text is being selected.
        if (mActivity.getTerminalView().isSelectingText())
            mActivity.getTerminalView().stopTextSelectionMode();
        drawer.openDrawer(Gravity.LEFT);
    }



    private void showMoreMenu(@NonNull View anchor) {
        EmbeddedAssistant assistantAtOpen = visibleAssistant();
        TerminalSession sessionAtOpen = mActivity.getCurrentSession();
        PopupMenu popup = new PopupMenu(mActivity, anchor);
        popup.setForceShowIcon(true);
        addMenuItems(popup.getMenu(), mNavigationSettings.getVisibleActions(NavigationSettings.Menu.MORE));
        updateMenuState(popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            if (assistantAtOpen != visibleAssistant()) return false;
            NavigationAction action = NavigationAction.values()[item.getItemId()];
            if (!GLOBAL_ACTIONS.contains(action) && !WORKSPACE_SHORTCUTS.contains(action) &&
                assistantAtOpen == null && sessionAtOpen != mActivity.getCurrentSession()) return false;
            run(action);
            return true;
        });
        popup.show();
    }

    /** Add {@code actions} to {@code menu}. The item ids are the ordinals of the actions. */
    @VisibleForTesting
    static void addMenuItems(@NonNull Menu menu, @NonNull List<NavigationAction> actions) {
        for (NavigationAction action : actions)
            menu.add(Menu.NONE, action.ordinal(), Menu.NONE, action.getTitle()).setIcon(action.getIcon());
    }

    /** Show the state of the actions, and which are available. Like in the context menu of the terminal. */
    @VisibleForTesting
    public void updateMenuState(@NonNull Menu menu) {
        EmbeddedAssistant assistant = visibleAssistant();
        TerminalSession session = assistant == null ? mActivity.getCurrentSession() : null;
        boolean isAutoFillEnabled = assistant == null && mActivity.getTerminalView().isAutoFillEnabled();

        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            NavigationAction action = NavigationAction.values()[item.getItemId()];
            if (assistant != null && !GLOBAL_ACTIONS.contains(action) && !WORKSPACE_SHORTCUTS.contains(action)) {
                item.setEnabled(ASSISTANT_INPUT.contains(action) && assistant.getInputView() != null);
                continue;
            }
            if (assistant != null && WORKSPACE_SHORTCUTS.contains(action)) continue;
            switch (action) {
                case EXTRA_KEYS:
                    item.setTitle(mActivity.isTerminalToolbarShown() ?
                        R.string.action_hide_extra_keys : R.string.action_show_extra_keys);
                    break;
                case KEEP_SCREEN_ON:
                    item.setCheckable(true).setChecked(mActivity.getPreferences().shouldKeepScreenOn());
                    break;
                case KILL_PROCESS:
                    if (session != null)
                        item.setTitle(mActivity.getString(R.string.action_kill_process, session.getPid()));
                    item.setEnabled(session != null && session.isRunning());
                    break;
                case AUTOFILL_USERNAME:
                case AUTOFILL_PASSWORD:
                    item.setVisible(isAutoFillEnabled);
                    item.setEnabled(session != null);
                    break;
                case CLEAR:
                    item.setEnabled(canClearShell(session));
                    break;
                case ENTER:
                case KEYBOARD:
                    item.setEnabled(hasTerminalInput(session));
                    break;
                case RENAME_SESSION:
                case COPY_TRANSCRIPT:
                case PASTE:
                case SELECT_URL:
                case SHARE_TRANSCRIPT:
                case RESET_TERMINAL:
                case REPORT_ISSUE:
                    item.setEnabled(session != null);
                    break;
                default:
                    break;
            }
        }
    }

    private static boolean hasTerminalInput(TerminalSession session) {
        return session != null && session.isRunning() && session.getEmulator() != null;
    }

    private boolean canClearShell(TerminalSession session) {
        if (!hasTerminalInput(session) || session.getEmulator().isAlternateBufferActive()) return false;
        TermuxService service = mActivity.getTermuxService();
        if (service == null || service.getCliWorkspace().manages(session)) return false;
        TermuxSession managed = service.getTermuxSessionForTerminalSession(session);
        if (managed == null) return false;
        SessionKind kind = SessionKind.of(managed.getExecutionCommand());
        return kind == SessionKind.LOCAL_SHELL ||
            (kind == SessionKind.SSH && WattsCommand.getCloudDestination(managed.getExecutionCommand()) == null);
    }

    private void clearShell() {
        TerminalSession session = mActivity.getCurrentSession();
        if (!hasTerminalInput(session)) {
            mActivity.showToast(mActivity.getString(R.string.msg_session_unavailable), true);
            return;
        }
        if (!canClearShell(session)) {
            mActivity.showToast(mActivity.getString(R.string.msg_clear_shell_only), true);
            return;
        }
        if (mActivity.getTerminalView().isSelectingText())
            mActivity.getTerminalView().stopTextSelectionMode();
        mActivity.getTerminalView().setTopRow(0);
        mActivity.getTerminalView().invalidate();
        session.getEmulator().paste("clear");
        sendEnter();
    }

    private void sendEnter() {
        if (!hasTerminalInput(mActivity.getCurrentSession())) return;
        mActivity.getTerminalView().onKeyDown(KeyEvent.KEYCODE_ENTER,
            new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
    }

    private void toggleSoftKeyboard() {
        // Keep the focus of the toolbar text input if it is being used, since it also receives soft keyboard input.
        if (!mActivity.isTerminalToolbarShown() || !mActivity.isTerminalToolbarTextInputViewSelected())
            mActivity.getTerminalView().requestFocus();
        mActivity.getTermuxTerminalViewClient().onToggleSoftKeyboardRequest();
    }

    /**
     * Run {@code action} once the window of {@code view} has focus. A popup menu still has it while its item
     * click is handled, and the window manager only gives it back some time after the popup is dismissed.
     * Until then the input method is not connected to the window and ignores requests to show it.
     */
    @VisibleForTesting
    static void runWithWindowFocus(@NonNull View view, @NonNull Runnable action) {
        if (view.hasWindowFocus()) {
            view.post(action);
            return;
        }

        view.getViewTreeObserver().addOnWindowFocusChangeListener(new ViewTreeObserver.OnWindowFocusChangeListener() {
            @Override
            public void onWindowFocusChanged(boolean hasFocus) {
                if (!hasFocus) return;
                view.getViewTreeObserver().removeOnWindowFocusChangeListener(this);
                // Post since the input method is only told about the focus change after the listeners are called.
                view.post(action);
            }
        });
    }

}
