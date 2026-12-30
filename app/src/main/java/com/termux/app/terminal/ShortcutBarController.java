package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.PopupMenu;
import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.activities.SettingsActivity;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.logger.Logger;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.file.TermuxFileUtils;
import com.termux.shared.termux.interact.TextInputDialogUtils;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Controls the OmaTerm shortcut bar shown below the terminal. All actions are delegated to the existing
 * session and view clients of the {@link TermuxActivity}.
 */
public final class ShortcutBarController {

    /** The {@code termux.properties} key for the path of the WATTS CLI executable. */
    public static final String KEY_WATTS_CLI_PATH = "watts-cli-path";
    public static final String DEFAULT_WATTS_CLI_PATH = "$PREFIX/bin/watts";

    private static final File SSH_EXECUTABLE = new File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, "ssh");
    private static final File SSH_CONFIG_FILE = new File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".ssh/config");

    private static final String LOG_TAG = "ShortcutBarController";

    private final TermuxActivity mActivity;

    public ShortcutBarController(@NonNull TermuxActivity activity) {
        mActivity = activity;
    }

    /** Should be called when mActivity.onCreate() is called, after its clients have been set. */
    public void onCreate() {
        mActivity.findViewById(R.id.shortcut_watts).setOnClickListener(v -> openWatts());
        mActivity.findViewById(R.id.shortcut_shell).setOnClickListener(v ->
            mActivity.getTermuxTerminalSessionClient().addNewSession(false, null));
        mActivity.findViewById(R.id.shortcut_ssh).setOnClickListener(v -> openSsh());
        mActivity.findViewById(R.id.shortcut_sessions).setOnClickListener(v -> toggleSessionsDrawer());
        mActivity.findViewById(R.id.shortcut_more).setOnClickListener(this::showMoreMenu);
    }



    private void openWatts() {
        // Read from disk since only keys known to upstream are cached. Will be null if file is malformed.
        Properties properties = mActivity.getProperties().getProperties(false);
        File executable = resolveWattsExecutable(properties == null ? null : properties.getProperty(KEY_WATTS_CLI_PATH));

        if (!executable.isAbsolute() || !executable.isFile() || !executable.canExecute()) {
            new AlertDialog.Builder(mActivity)
                .setTitle(R.string.title_watts_not_configured)
                .setMessage(mActivity.getString(R.string.msg_watts_not_configured, executable.getPath(), KEY_WATTS_CLI_PATH))
                .setPositiveButton(android.R.string.ok, null)
                .show();
            return;
        }

        TerminalSession runningSession = getRunningSession(executable.getPath());
        if (runningSession != null) {
            mActivity.getTermuxTerminalSessionClient().setCurrentSession(runningSession);
            mActivity.getDrawer().closeDrawers();
        } else {
            mActivity.getTermuxTerminalSessionClient().addNewSession(executable.getPath(), null, false,
                mActivity.getString(R.string.shortcut_watts));
        }
    }

    @NonNull
    @VisibleForTesting
    static File resolveWattsExecutable(@Nullable String configuredPath) {
        String path = configuredPath == null ? "" : configuredPath.trim();
        return new File(TermuxFileUtils.getExpandedTermuxPath(path.isEmpty() ? DEFAULT_WATTS_CLI_PATH : path));
    }

    @Nullable
    private TerminalSession getRunningSession(@NonNull String executable) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return null;

        for (TermuxSession session : service.getTermuxSessions()) {
            if (session.getTerminalSession().isRunning() && isCommandForExecutable(session.getExecutionCommand(), executable))
                return session.getTerminalSession();
        }
        return null;
    }

    /**
     * Check if {@code command} was started for {@code executable}. For scripts, {@link TermuxSession} replaces
     * the executable with the interpreter and passes the script as its first argument.
     */
    @VisibleForTesting
    static boolean isCommandForExecutable(@NonNull ExecutionCommand command, @NonNull String executable) {
        return executable.equals(command.executable) ||
            (command.arguments != null && command.arguments.length > 1 && executable.equals(command.arguments[1]));
    }



    private void openSsh() {
        if (!SSH_EXECUTABLE.canExecute()) {
            new AlertDialog.Builder(mActivity)
                .setTitle(R.string.title_ssh_not_installed)
                .setMessage(R.string.msg_ssh_not_installed)
                .setPositiveButton(android.R.string.ok, null)
                .show();
            return;
        }

        List<String> hosts = readSshConfigHosts();
        if (hosts.isEmpty()) {
            showSshDestinationInput(null);
            return;
        }

        new AlertDialog.Builder(mActivity)
            .setTitle(R.string.title_ssh_select_host)
            .setItems(hosts.toArray(new String[0]), (dialog, which) -> connectSsh(hosts.get(which)))
            .setPositiveButton(R.string.action_ssh_enter_host, (dialog, which) -> showSshDestinationInput(null))
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    @NonNull
    private List<String> readSshConfigHosts() {
        if (!SSH_CONFIG_FILE.isFile()) return Collections.emptyList();

        try (Reader reader = new InputStreamReader(new FileInputStream(SSH_CONFIG_FILE), StandardCharsets.UTF_8)) {
            return SshDestination.readConfigHosts(reader);
        } catch (IOException e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to read ssh config", e);
            return Collections.emptyList();
        }
    }

    private void showSshDestinationInput(@Nullable String initialText) {
        TextInputDialogUtils.textInput(mActivity, R.string.title_ssh_enter_host, initialText,
            R.string.action_ssh_connect, this::connectSsh, -1, null, -1, null, null);
    }

    private void connectSsh(@NonNull String input) {
        SshDestination destination = SshDestination.parse(input);
        if (destination == null) {
            mActivity.showToast(mActivity.getString(R.string.error_ssh_invalid_host), true);
            showSshDestinationInput(input);
            return;
        }

        mActivity.getTermuxTerminalSessionClient().addNewSession(SSH_EXECUTABLE.getPath(),
            destination.toArguments(), false, input.trim());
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
