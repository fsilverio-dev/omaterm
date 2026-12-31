package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.PopupMenu;
import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.chatgpt.ChatGptPickerDialogFragment;
import com.termux.shared.activity.ActivityUtils;

/**
 * Controls the OmaTerm shortcut bar shown below the terminal. All actions are delegated to the existing
 * session and view clients of the {@link TermuxActivity}.
 */
public final class ShortcutBarController {

    private final TermuxActivity mActivity;
    private final WattsLauncher mWattsLauncher;
    private final SshLauncher mSshLauncher;

    public ShortcutBarController(@NonNull TermuxActivity activity) {
        mActivity = activity;
        LauncherSettings settings = new LauncherSettings(activity);
        mWattsLauncher = new WattsLauncher(activity, settings);
        mSshLauncher = new SshLauncher(activity, settings, WattsCommand.SSH_EXECUTABLE, host ->
            activity.getTermuxTerminalSessionClient().addNewSession(WattsCommand.SSH_EXECUTABLE.getPath(),
                host.toArguments(), false, host.toString()));
    }

    /** Should be called when mActivity.onCreate() is called, after its clients have been set. */
    public void onCreate() {
        View watts = mActivity.findViewById(R.id.shortcut_watts);
        watts.setOnClickListener(v -> mWattsLauncher.open());
        watts.setOnLongClickListener(v -> {
            mWattsLauncher.choose();
            return true;
        });
        mActivity.findViewById(R.id.shortcut_shell).setOnClickListener(v ->
            mActivity.getTermuxTerminalSessionClient().addNewSession(false, null));
        View ssh = mActivity.findViewById(R.id.shortcut_ssh);
        ssh.setOnClickListener(v -> mSshLauncher.open());
        ssh.setOnLongClickListener(v -> {
            mSshLauncher.choose();
            return true;
        });
        mActivity.findViewById(R.id.shortcut_sessions).setOnClickListener(v -> toggleSessionsDrawer());
        mActivity.findViewById(R.id.shortcut_more).setOnClickListener(this::showMoreMenu);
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
        PopupMenu menu = new PopupMenu(mActivity, anchor);
        menu.inflate(R.menu.menu_shortcut_bar_more);
        menu.getMenu().findItem(R.id.shortcut_more_extra_keys).setTitle(
            mActivity.isTerminalToolbarShown() ?
                R.string.action_hide_extra_keys : R.string.action_show_extra_keys);
        menu.setOnMenuItemClickListener(this::onMoreMenuItemClick);
        menu.show();
    }

    private boolean onMoreMenuItemClick(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.shortcut_more_keyboard) {
            runWithWindowFocus(mActivity.getTerminalView(), this::toggleSoftKeyboard);
        } else if (id == R.id.shortcut_more_extra_keys) {
            mActivity.toggleTerminalToolbar();
        } else if (id == R.id.shortcut_more_paste) {
            mActivity.getTermuxTerminalViewClient().doPaste();
        } else if (id == R.id.shortcut_more_rename_session) {
            mActivity.getTermuxTerminalSessionClient().renameSession(mActivity.getCurrentSession());
        } else if (id == R.id.shortcut_more_failsafe_session) {
            mActivity.getTermuxTerminalSessionClient().addNewSession(true, null);
        } else if (id == R.id.shortcut_more_terminal_menu) {
            mActivity.getTerminalView().post(() -> mActivity.getTerminalView().showContextMenu());
        } else if (id == R.id.shortcut_more_chatgpt) {
            ChatGptPickerDialogFragment.show(mActivity);
        } else if (id == R.id.shortcut_more_settings) {
            ActivityUtils.startActivity(mActivity, new Intent(mActivity, SettingsActivity.class));
        } else {
            return false;
        }
        return true;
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
