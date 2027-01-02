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
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.webkit.WebView;
import android.widget.ArrayAdapter;
import android.widget.CheckedTextView;
import android.widget.ListView;
import android.widget.PopupWindow;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.ListPopupWindow;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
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

    private static final Set<NavigationAction> KEEP_MORE_OPEN = EnumSet.of(NavigationAction.PASTE,
        NavigationAction.ENTER, NavigationAction.TAB, NavigationAction.CLEAR, NavigationAction.COPY_TRANSCRIPT,
        NavigationAction.KEYBOARD,
        NavigationAction.EXTRA_KEYS, NavigationAction.KEEP_SCREEN_ON, NavigationAction.RESET_TERMINAL);

    private final TermuxActivity mActivity;
    private final NavigationSettings mNavigationSettings;
    private final CliLauncher mCliLauncher;
    private final SshLauncher mSshLauncher;
    private final SshRecovery mSshRecovery;
    private final Set<Runnable> mPendingFocusActions = new LinkedHashSet<>();
    private final Map<NavigationAction, Runnable> mHandlers = new EnumMap<>(NavigationAction.class);

    private ListPopupWindow mMorePopup;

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
            runForCurrentWorkspace(mActivity.getTerminalView(), () -> {
                if (visibleAssistant() == null) toggleSoftKeyboard();
            }));
        mHandlers.put(NavigationAction.COPY_TRANSCRIPT, () ->
            mActivity.getTermuxTerminalViewClient().copySessionTranscript());
        mHandlers.put(NavigationAction.PASTE, () -> mActivity.getTermuxTerminalViewClient().doPaste());
        mHandlers.put(NavigationAction.ENTER, this::sendEnter);
        mHandlers.put(NavigationAction.TAB, this::sendTab);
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
        // The workspace generation also changes when navigation keeps the same WebView.
        runForCurrentWorkspace(mActivity.getWindow().getDecorView(), () -> {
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
    void onSessionFinished(@NonNull ExecutionCommand command, TerminalSession finishedSession) {
        if (OpenSshInstall.isInstallSession(WattsCommand.SSH_EXECUTABLE, command))
            mSshRecovery.onInstallFinished(finishedSession == mActivity.getCurrentSession() && visibleAssistant() == null);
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



    @SuppressLint("RestrictedApi") // ListPopupWindow does not expose the underlying PopupWindow.
    private void showMoreMenu(@NonNull View anchor) {
        if (dismissMoreMenu()) return;
        Object workspace = moreWorkspace();
        Menu menu = new PopupMenu(mActivity, anchor).getMenu();
        addMenuItems(menu, mNavigationSettings.getVisibleActions(NavigationSettings.Menu.MORE));
        updateMenuState(menu);
        List<MenuItem> visibleItems = new ArrayList<>();
        for (int i = 0; i < menu.size(); i++) {
            if (menu.getItem(i).isVisible()) visibleItems.add(menu.getItem(i));
        }

        ListPopupWindow popup = new ListPopupWindow(mActivity);
        mMorePopup = popup;
        popup.setAnchorView(anchor);
        popup.setDropDownGravity(Gravity.END);
        int maxWidth = Math.round(280 * anchor.getResources().getDisplayMetrics().density);
        popup.setWidth(Math.min(maxWidth, anchor.getResources().getDisplayMetrics().widthPixels));
        // Keep the activity (and its editor input connection) focused when a row is tapped.
        popup.setModal(false);
        // An outside event on down could dismiss the popup before the More button gets its click.
        // Let the activity handle outside taps so the anchor can toggle the same popup.
        popup.setForceIgnoreOutsideTouch(true);
        popup.setInputMethodMode(ListPopupWindow.INPUT_METHOD_NEEDED);
        popup.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ArrayAdapter<MenuItem> adapter = new ArrayAdapter<MenuItem>(mActivity,
            android.R.layout.simple_list_item_multiple_choice, visibleItems) {
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int position) { return getItem(position).isEnabled(); }

            @NonNull
            @Override
            public View getView(int position, View recycled, @NonNull ViewGroup parent) {
                CheckedTextView row = (CheckedTextView) super.getView(position, recycled, parent);
                MenuItem item = getItem(position);
                row.setText(item.getTitle());
                row.setEnabled(item.isEnabled());
                row.setChecked(item.isChecked());
                int checkmark = item.isChecked() ? android.R.drawable.checkbox_on_background :
                    android.R.drawable.checkbox_off_background;
                row.setCheckMarkDrawable(item.isCheckable() ? AppCompatResources.getDrawable(row.getContext(), checkmark) : null);
                row.setCompoundDrawablesRelativeWithIntrinsicBounds(item.getIcon(), null, null, null);
                row.setCompoundDrawablePadding(Math.round(12 * row.getResources().getDisplayMetrics().density));
                return row;
            }
        };
        popup.setAdapter(adapter);
        popup.setOnItemClickListener((parent, row, position, id) -> {
            if (workspace != moreWorkspace()) {
                dismissMoreMenu();
                return;
            }
            MenuItem item = adapter.getItem(position);
            updateMenuState(menu);
            if (!item.isEnabled() || !item.isVisible()) {
                adapter.notifyDataSetChanged();
                return;
            }
            NavigationAction action = NavigationAction.values()[item.getItemId()];
            if (!KEEP_MORE_OPEN.contains(action)) dismissMoreMenu();
            run(action);
            if (mMorePopup == popup) {
                updateMenuState(menu);
                adapter.notifyDataSetChanged();
            }
        });
        ViewTreeObserver.OnGlobalLayoutListener workspaceListener = () -> {
            if (workspace != moreWorkspace()) dismissMoreMenu();
        };
        anchor.getViewTreeObserver().addOnGlobalLayoutListener(workspaceListener);
        popup.setOnDismissListener(() -> {
            if (anchor.getViewTreeObserver().isAlive())
                anchor.getViewTreeObserver().removeOnGlobalLayoutListener(workspaceListener);
            if (mMorePopup == popup) mMorePopup = null;
        });
        popup.show();
    }

    private Object moreWorkspace() {
        EmbeddedAssistant assistant = visibleAssistant();
        if (assistant == null) return mActivity.getCurrentSession();
        WebView editor = assistant.getInputView();
        return editor == null ? assistant : editor;
    }

    /** The non-modal popup only delivers outside touches to the activity window. */
    public void onActivityTouchDown(float screenX, float screenY) {
        if (mMorePopup == null) return;
        View anchor = mMorePopup.getAnchorView();
        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        if (screenX < location[0] || screenX >= location[0] + anchor.getWidth() ||
            screenY < location[1] || screenY >= location[1] + anchor.getHeight()) dismissMoreMenu();
    }

    public boolean dismissMoreMenu() {
        if (mMorePopup == null) return false;
        mMorePopup.dismiss();
        return true;
    }

    /** Navigate the non-modal list without taking keyboard focus from the workspace. */
    public boolean onMoreKeyDown(int keyCode, KeyEvent event) {
        if (mMorePopup == null) return false;
        ListView list = mMorePopup.getListView();
        if (list == null) return false;
        int selected = list.getSelectedItemPosition();
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            int step = keyCode == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
            int start = selected < 0 && step < 0 ? list.getCount() : selected;
            for (int position = start + step; position >= 0 && position < list.getCount(); position += step) {
                if (list.getAdapter().isEnabled(position)) {
                    mMorePopup.setSelection(position);
                    break;
                }
            }
            return true;
        }
        if (selected >= 0 && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
            if (event.getRepeatCount() == 0) mMorePopup.performItemClick(selected);
            return true;
        }
        return false;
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
                case TAB:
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
        session.getEmulator().paste("clear", true);
    }

    private void sendEnter() {
        if (!hasTerminalInput(mActivity.getCurrentSession())) return;
        mActivity.getTerminalView().onKeyDown(KeyEvent.KEYCODE_ENTER,
            new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
    }

    private void sendTab() {
        if (!hasTerminalInput(mActivity.getCurrentSession())) return;
        // Use the terminal's key mapping with no modifiers, even if an extra key is latched.
        if (mActivity.getTerminalView().isSelectingText())
            mActivity.getTerminalView().stopTextSelectionMode();
        mActivity.getTerminalView().handleKeyCode(KeyEvent.KEYCODE_TAB, 0);
    }

    private void toggleSoftKeyboard() {
        // Keep the focus of the toolbar text input if it is being used, since it also receives soft keyboard input.
        if (!mActivity.isTerminalToolbarShown() || !mActivity.isTerminalToolbarTextInputViewSelected())
            mActivity.getTerminalView().requestFocus();
        mActivity.getTermuxTerminalViewClient().onToggleSoftKeyboardRequest();
    }

    public void cancelDeferredActions() {
        for (Runnable cancel : mPendingFocusActions) cancel.run();
        mPendingFocusActions.clear();
        mSshRecovery.cancelPendingAction();
    }

    private void runForCurrentWorkspace(View view, Runnable action) {
        long generation = mActivity.getWorkspaceGeneration();
        Object workspace = moreWorkspace();
        TerminalSession session = mActivity.getCurrentSession();
        class WorkspaceAction implements Runnable {
            private Runnable cancel;

            @Override
            public void run() {
                mPendingFocusActions.remove(cancel);
                if (mActivity.isVisible() && !mActivity.isFinishing() && !mActivity.isDestroyed() &&
                    generation == mActivity.getWorkspaceGeneration() && workspace == moreWorkspace() &&
                    session == mActivity.getCurrentSession()) action.run();
            }
        }

        WorkspaceAction pending = new WorkspaceAction();
        pending.cancel = runWithWindowFocus(view, pending);
        mPendingFocusActions.add(pending.cancel);
    }

    /** Wait for window focus to return from a modal window, then let the IME observe the change first. */
    @VisibleForTesting
    static Runnable runWithWindowFocus(@NonNull View view, @NonNull Runnable action) {
        class FocusAction implements ViewTreeObserver.OnWindowFocusChangeListener, Runnable {
            private boolean cancelled;

            void cancel() {
                cancelled = true;
                stopWaiting();
                view.removeCallbacks(this);
            }

            void stopWaiting() {
                ViewTreeObserver observer = view.getViewTreeObserver();
                if (observer.isAlive()) observer.removeOnWindowFocusChangeListener(this);
            }

            @Override
            public void onWindowFocusChanged(boolean hasFocus) {
                if (!hasFocus || cancelled) return;
                stopWaiting();
                view.post(this);
            }

            @Override
            public void run() {
                if (cancelled) return;
                if (view.hasWindowFocus()) action.run();
                else view.getViewTreeObserver().addOnWindowFocusChangeListener(this);
            }
        }

        FocusAction pending = new FocusAction();
        if (view.hasWindowFocus()) view.post(pending);
        else view.getViewTreeObserver().addOnWindowFocusChangeListener(pending);
        return pending::cancel;
    }

}
