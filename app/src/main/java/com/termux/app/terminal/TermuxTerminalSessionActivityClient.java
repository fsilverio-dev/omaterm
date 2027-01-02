package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.text.TextUtils;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.R;
import com.termux.shared.interact.ShareUtils;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.termux.interact.TextInputDialogUtils;
import com.termux.app.TermuxActivity;
import com.termux.shared.termux.terminal.TermuxTerminalSessionClientBase;
import com.termux.shared.termux.TermuxConstants;
import com.termux.app.TermuxService;
import com.termux.shared.termux.settings.properties.TermuxPropertyConstants;
import com.termux.shared.termux.terminal.io.BellHandler;
import com.termux.shared.logger.Logger;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.terminal.TextStyle;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The {@link TerminalSessionClient} implementation that may require an {@link Activity} for its interface methods. */
public class TermuxTerminalSessionActivityClient extends TermuxTerminalSessionClientBase {

    private final TermuxActivity mActivity;

    private static final int MAX_SESSIONS = 8;

    private static final String PREFERENCES_RECENT_SHELLS = "omaterm_sessions";
    private static final String KEY_RECENT_SHELLS = "recent_shells";

    private SoundPool mBellSoundPool;

    private int mBellSoundId;

    /** The sessions that the user is closing, and whose process has not ended yet. */
    private final Set<TerminalSession> mClosingSessions = new HashSet<>();

    private static final String LOG_TAG = "TermuxTerminalSessionActivityClient";

    public TermuxTerminalSessionActivityClient(TermuxActivity activity) {
        this.mActivity = activity;
    }

    /**
     * Should be called when mActivity.onCreate() is called
     */
    public void onCreate() {
        // Set terminal fonts and colors
        checkForFontAndColors();
    }

    /**
     * Should be called when mActivity.onStart() is called
     */
    public void onStart() {
        // The service has connected, but data may have changed since we were last in the foreground.
        // Get the session stored in shared preferences stored by {@link #onStop} if its valid,
        // otherwise get the last session currently running.
        if (mActivity.getTermuxService() != null) {
            setCurrentSession(getCurrentStoredSessionOrLast());
            termuxSessionListNotifyUpdated();
        }

        // The current terminal session may have changed while being away, force
        // a refresh of the displayed terminal.
        mActivity.getTerminalView().onScreenUpdated();
    }

    /**
     * Should be called when mActivity.onResume() is called
     */
    public void onResume() {
        // Just initialize the mBellSoundPool and load the sound, otherwise bell might not run
        // the first time bell key is pressed and play() is called, since sound may not be loaded
        // quickly enough before the call to play(). https://stackoverflow.com/questions/35435625
        loadBellSoundPool();
    }

    /**
     * Should be called when mActivity.onStop() is called
     */
    public void onStop() {
        // Store current session in shared preferences so that it can be restored later in
        // {@link #onStart} if needed.
        setCurrentStoredSession();

        // Release mBellSoundPool resources, specially to prevent exceptions like the following to be thrown
        // java.util.concurrent.TimeoutException: android.media.SoundPool.finalize() timed out after 10 seconds
        // Bell is not played in background anyways
        // Related: https://stackoverflow.com/a/28708351/14686958
        releaseBellSoundPool();
    }

    /**
     * Should be called when mActivity.reloadActivityStyling() is called
     */
    public void onReloadActivityStyling() {
        // Set terminal fonts and colors
        checkForFontAndColors();
    }



    @Override
    public void onTextChanged(@NonNull TerminalSession changedSession) {
        if (!mActivity.isVisible()) return;

        if (mActivity.getCurrentSession() == changedSession) mActivity.getTerminalView().onScreenUpdated();
    }

    @Override
    public void onTitleChanged(@NonNull TerminalSession updatedSession) {
        if (!mActivity.isVisible()) return;

        termuxSessionListNotifyUpdated();
    }

    public void onServiceStopping() {
        mActivity.finishActivityIfNotFinishing();
    }

    @Override
    public void onSessionFinished(@NonNull TerminalSession finishedSession) {
        if (finishedSession == mActivity.getCurrentSession()) mActivity.onWorkspaceChanged();
        TermuxService service = mActivity.getTermuxService();

        if (service == null || service.wantsToStop()) {
            // The service wants to stop as soon as possible.
            mActivity.finishActivityIfNotFinishing();
            return;
        }

        service.getCliWorkspace().onFinished(finishedSession);
        int index = service.getIndexOfSession(finishedSession);
        boolean isClosedByUser = mClosingSessions.remove(finishedSession);

        // For plugin commands that expect the result back, we should immediately close the session
        // and send the result back instead of waiting fo the user to press enter.
        // The plugin can handle/show errors itself.
        boolean isPluginExecutionCommandWithPendingResult = false;
        TermuxSession termuxSession = service.getTermuxSession(index);
        if (termuxSession != null) {
            isPluginExecutionCommandWithPendingResult = termuxSession.getExecutionCommand().isPluginExecutionCommandWithPendingResult();
            if (isPluginExecutionCommandWithPendingResult)
                Logger.logVerbose(LOG_TAG, "The \"" + finishedSession.mSessionName + "\" session will be force finished automatically since result in pending.");
        }

        // If not visible, then ssh is checked when it is used the next time.
        ShortcutBarController shortcutBar = mActivity.getShortcutBarController();
        if (shortcutBar != null && termuxSession != null && mActivity.isVisible() && !isClosedByUser)
            shortcutBar.onSessionFinished(termuxSession.getExecutionCommand(), finishedSession);

        if (mActivity.isVisible() && finishedSession != mActivity.getCurrentSession()) {
            // Show toast for non-current sessions that exit.
            // Verify that session was not removed before we got told about it finishing:
            if (index >= 0)
                mActivity.showToast(toToastTitle(finishedSession) + " - exited", true);
        } else if (mActivity.isVisible() && termuxSession != null && !isClosedByUser) {
            CliLauncher.onCurrentSessionFinished(mActivity, termuxSession);
        }

        if (isClosedByUser || finishedSession.getExitStatus() == 0) {
            removeFinishedSession(finishedSession);
        } else if (mActivity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK)) {
            // On Android TV devices we need to use older behaviour because we may
            // not be able to have multiple launcher icons.
            if (service.getTermuxSessionsSize() > 1 || isPluginExecutionCommandWithPendingResult) {
                removeFinishedSession(finishedSession);
            }
        } else {
            // Once we have a separate launcher icon for the failsafe session, it
            // should be safe to auto-close session on exit code '130'.
            if (finishedSession.getExitStatus() == 130 || isPluginExecutionCommandWithPendingResult) {
                removeFinishedSession(finishedSession);
            }
        }
    }

    @Override
    public void onCopyTextToClipboard(@NonNull TerminalSession session, String text) {
        if (!mActivity.isVisible()) return;

        ShareUtils.copyTextToClipboard(mActivity, text);
    }

    @Override
    public void onInputRejected(@NonNull TerminalSession session) {
        super.onInputRejected(session);
        showInputFailure(session, R.string.msg_terminal_input_rejected);
    }

    @Override
    public void onProtocolResponseRejected(@NonNull TerminalSession session) {
        super.onProtocolResponseRejected(session);
        showInputFailure(session, R.string.msg_terminal_protocol_response_rejected);
    }

    @Override
    public void onInputDeliveryFailed(@NonNull TerminalSession session, @NonNull IOException error) {
        super.onInputDeliveryFailed(session, error);
        showInputFailure(session, R.string.msg_terminal_input_delivery_failed);
    }

    private void showInputFailure(TerminalSession session, int message) {
        if (mActivity.isVisible() && session == mActivity.getCurrentSession() && mActivity.getTerminalView().isShown())
            mActivity.showToast(mActivity.getString(message), true);
    }

    @Override
    public void onPasteTextFromClipboard(@Nullable TerminalSession session) {
        if (!mActivity.isVisible() || !mActivity.getTerminalView().isShown()) return;
        TerminalSession target = session == null ? mActivity.getCurrentSession() : session;
        if (target == null || target != mActivity.getCurrentSession() || target.getEmulator() == null) return;

        String text = ShareUtils.getTextStringFromClipboardIfSet(mActivity, true);
        if (text != null) target.getEmulator().paste(text);
    }

    @Override
    public void onBell(@NonNull TerminalSession session) {
        if (!mActivity.isVisible()) return;

        switch (mActivity.getProperties().getBellBehaviour()) {
            case TermuxPropertyConstants.IVALUE_BELL_BEHAVIOUR_VIBRATE:
                BellHandler.getInstance(mActivity).doBell();
                break;
            case TermuxPropertyConstants.IVALUE_BELL_BEHAVIOUR_BEEP:
                loadBellSoundPool();
                if (mBellSoundPool != null)
                    mBellSoundPool.play(mBellSoundId, 1.f, 1.f, 1, 0, 1.f);
                break;
            case TermuxPropertyConstants.IVALUE_BELL_BEHAVIOUR_IGNORE:
                // Ignore the bell character.
                break;
        }
    }

    @Override
    public void onColorsChanged(@NonNull TerminalSession changedSession) {
        if (mActivity.getCurrentSession() == changedSession)
            updateBackgroundColor();
    }

    @Override
    public void onTerminalCursorStateChange(boolean enabled) {
        // Do not start cursor blinking thread if activity is not visible
        if (enabled && !mActivity.isVisible()) {
            Logger.logVerbose(LOG_TAG, "Ignoring call to start cursor blinking since activity is not visible");
            return;
        }

        // If cursor is to enabled now, then start cursor blinking if blinking is enabled
        // otherwise stop cursor blinking
        mActivity.getTerminalView().setTerminalCursorBlinkerState(enabled, false);
    }

    @Override
    public void setTerminalShellPid(@NonNull TerminalSession terminalSession, int pid) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        
        TermuxSession termuxSession = service.getTermuxSessionForTerminalSession(terminalSession);
        if (termuxSession != null)
            termuxSession.getExecutionCommand().mPid = pid;
    }


    /**
     * Should be called when mActivity.onResetTerminalSession() is called
     */
    public void onResetTerminalSession() {
        // Ensure blinker starts again after reset if cursor blinking was disabled before reset like
        // with "tput civis" which would have called onTerminalCursorStateChange()
        mActivity.getTerminalView().setTerminalCursorBlinkerState(true, true);
    }



    @Override
    public Integer getTerminalCursorStyle() {
        return mActivity.getProperties().getTerminalCursorStyle();
    }



    /** Load mBellSoundPool */
    private synchronized void loadBellSoundPool() {
        if (mBellSoundPool == null) {
            mBellSoundPool = new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
                new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build()).build();

            try {
                mBellSoundId = mBellSoundPool.load(mActivity, com.termux.shared.R.raw.bell, 1);
            } catch (Exception e){
                // Catch java.lang.RuntimeException: Unable to resume activity {com.termux/com.termux.app.TermuxActivity}: android.content.res.Resources$NotFoundException: File res/raw/bell.ogg from drawable resource ID
                Logger.logStackTraceWithMessage(LOG_TAG, "Failed to load bell sound pool", e);
            }
        }
    }

    /** Release mBellSoundPool resources */
    private synchronized void releaseBellSoundPool() {
        if (mBellSoundPool != null) {
            mBellSoundPool.release();
            mBellSoundPool = null;
        }
    }



    /** Try switching to session. */
    public void setCurrentSession(TerminalSession session) {
        if (session == null) return;

        if (mActivity.getTerminalView().attachSession(session)) {
            mActivity.onWorkspaceChanged();
            // notify about switched session if not already displaying the session
            notifyOfSessionChange();
        }

        // We call the following even when the session is already being displayed since config may
        // be stale, like current session not selected or scrolled to.
        checkAndScrollToSession(session);
        updateBackgroundColor();
        rememberIfLocalShell(session);
        mActivity.updateWorkspace();
    }

    void notifyOfSessionChange() {
        if (!mActivity.isVisible()) return;

        if (!mActivity.getProperties().areTerminalSessionChangeToastsDisabled()) {
            TerminalSession session = mActivity.getCurrentSession();
            mActivity.showToast(toToastTitle(session), false);
        }
    }

    public void switchToSession(boolean forward) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;

        TerminalSession currentTerminalSession = mActivity.getCurrentSession();
        int index = service.getIndexOfSession(currentTerminalSession);
        int size = service.getTermuxSessionsSize();
        if (forward) {
            if (++index >= size) index = 0;
        } else {
            if (--index < 0) index = size - 1;
        }

        TermuxSession termuxSession = service.getTermuxSession(index);
        if (termuxSession != null)
            setCurrentSession(termuxSession.getTerminalSession());
    }

    public void switchToSession(int index) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;

        TermuxSession termuxSession = service.getTermuxSession(index);
        if (termuxSession != null)
            setCurrentSession(termuxSession.getTerminalSession());
    }

    @SuppressLint("InflateParams")
    public void renameSession(final TerminalSession sessionToRename) {
        if (sessionToRename == null) return;

        TextInputDialogUtils.textInput(mActivity, R.string.title_rename_session, sessionToRename.mSessionName, R.string.action_rename_session_confirm, text -> {
            renameSession(sessionToRename, text);
            termuxSessionListNotifyUpdated();
        }, -1, null, -1, null, null);
    }

    private void renameSession(TerminalSession sessionToRename, String text) {
        if (sessionToRename == null) return;
        sessionToRename.mSessionName = text;
        TermuxService service = mActivity.getTermuxService();
        if (service != null) {
            TermuxSession termuxSession = service.getTermuxSessionForTerminalSession(sessionToRename);
            if (termuxSession != null)
                termuxSession.getExecutionCommand().shellName = text;
        }
    }

    public void addNewSession(boolean isFailSafe, String sessionName) {
        addNewSession(null, null, isFailSafe, sessionName);
    }

    /** Switch to the most recently used local shell, or start one if there is none. */
    public void openLocalShell() {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;

        TerminalSession shell = findRecentLocalShell(service);
        if (shell == null) {
            addNewSession(false, null);
        } else {
            setCurrentSession(shell);
            mActivity.getDrawer().closeDrawers();
        }
    }

    /** Select an ordinary SSH session using its launch arguments, which include the host, user and port. */
    public boolean resumeSshSession(@NonNull SshDestination destination) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return false;

        WattsCommand command = WattsCommand.of(WattsCommand.SSH_EXECUTABLE, destination.toArguments());
        TerminalSession current = mActivity.getCurrentSession();
        TerminalSession match = null;
        // Prefer the selected match, then the last matching session in the sidebar.
        for (int i = service.getTermuxSessionsSize() - 1; i >= 0; i--) {
            TermuxSession candidate = service.getTermuxSession(i);
            if (candidate == null) continue;
            TerminalSession session = candidate.getTerminalSession();
            if (!session.isRunning() || mClosingSessions.contains(session) ||
                service.getCliWorkspace().manages(session)) continue;

            if (!command.matches(candidate.getExecutionCommand())) continue;

            if (match == null || session == current) match = session;
            if (session == current) break;
        }
        if (match == null) return false;

        setCurrentSession(match);
        mActivity.getDrawer().closeDrawers();
        return true;
    }

    @Nullable
    private TerminalSession findRecentLocalShell(@NonNull TermuxService service) {
        for (String handle : getRecentShells()) {
            TerminalSession session = service.getTerminalSessionForHandle(handle);
            if (session != null && session.isRunning() && !service.getCliWorkspace().manages(session)) return session;
        }
        // None has been shown yet, like one that another app started.
        for (int i = service.getTermuxSessionsSize() - 1; i >= 0; i--) {
            TermuxSession session = service.getTermuxSession(i);
            if (session != null && session.getTerminalSession().isRunning() &&
                !service.getCliWorkspace().manages(session.getTerminalSession()) &&
                SessionKind.isLocalShell(session.getExecutionCommand())) return session.getTerminalSession();
        }
        return null;
    }

    private SharedPreferences getRecentShellPreferences() {
        return mActivity.getSharedPreferences(PREFERENCES_RECENT_SHELLS, Context.MODE_PRIVATE);
    }

    /** The handles of the local shells that were shown, the most recent one first. */
    private List<String> getRecentShells() {
        String value = getRecentShellPreferences().getString(KEY_RECENT_SHELLS, "");
        return new ArrayList<>(Arrays.asList(TextUtils.split(value, ",")));
    }

    private void rememberIfLocalShell(@NonNull TerminalSession session) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        TermuxSession termuxSession = service.getTermuxSessionForTerminalSession(session);
        if (termuxSession == null || !SessionKind.isLocalShell(termuxSession.getExecutionCommand())) return;

        List<String> handles = getRecentShells();
        handles.remove(session.mHandle);
        handles.add(0, session.mHandle);
        while (handles.size() > MAX_SESSIONS) handles.remove(handles.size() - 1);
        getRecentShellPreferences().edit().putString(KEY_RECENT_SHELLS, TextUtils.join(",", handles)).apply();
    }

    /**
     * Add a new session that runs {@code executablePath} directly with {@code arguments}, without a shell.
     * The default shell is started if {@code executablePath} is {@code null}.
     */
    @Nullable
    public TerminalSession addNewSession(@Nullable String executablePath, @Nullable String[] arguments, boolean isFailSafe, @Nullable String sessionName) {
        return addNewSession(executablePath, arguments, isFailSafe, sessionName, null);
    }

    @Nullable
    TerminalSession addNewSession(@Nullable String executablePath, @Nullable String[] arguments, boolean isFailSafe,
                                  @Nullable String sessionName, @Nullable String directory) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return null;

        if (service.getTermuxSessionsSize() >= MAX_SESSIONS) {
            new AlertDialog.Builder(mActivity).setTitle(R.string.title_max_terminals_reached).setMessage(R.string.msg_max_terminals_reached)
                .setPositiveButton(android.R.string.ok, null).show();
        } else {
            TerminalSession currentSession = mActivity.getCurrentSession();

            String workingDirectory;
            if (directory != null) {
                workingDirectory = directory;
            } else if (currentSession == null) {
                workingDirectory = mActivity.getProperties().getDefaultWorkingDirectory();
            } else {
                workingDirectory = currentSession.getCwd();
            }

            if (executablePath == null && !isFailSafe && TextUtils.isEmpty(sessionName))
                sessionName = mActivity.getString(R.string.session_name_shell);

            // The service asked to be stopped and left the foreground when the last session was closed.
            if (service.isTermuxSessionsEmpty())
                mActivity.startService(new Intent(mActivity, TermuxService.class));

            TermuxSession newTermuxSession = service.createTermuxSession(executablePath, arguments, null, workingDirectory, isFailSafe, sessionName);
            if (newTermuxSession == null) return null;

            TerminalSession newTerminalSession = newTermuxSession.getTerminalSession();
            setCurrentSession(newTerminalSession);

            mActivity.getDrawer().closeDrawers();
            return newTerminalSession;
        }
        return null;
    }

    public void setCurrentStoredSession() {
        TerminalSession currentSession = mActivity.getCurrentSession();
        if (currentSession != null)
            mActivity.getPreferences().setCurrentSession(currentSession.mHandle);
        else
            mActivity.getPreferences().setCurrentSession(null);
    }

    /** The current session as stored or the last one if that does not exist. */
    public TerminalSession getCurrentStoredSessionOrLast() {
        TerminalSession stored = getCurrentStoredSession();

        if (stored != null) {
            // If a stored session is in the list of currently running sessions, then return it
            return stored;
        } else {
            // Else return the last session currently running
            TermuxService service = mActivity.getTermuxService();
            if (service == null) return null;

            TermuxSession termuxSession = service.getLastTermuxSession();
            if (termuxSession != null)
                return termuxSession.getTerminalSession();
            else
                return null;
        }
    }

    private TerminalSession getCurrentStoredSession() {
        String sessionHandle = mActivity.getPreferences().getCurrentSession();

        // If no session is stored in shared preferences
        if (sessionHandle == null)
            return null;

        // Check if the session handle found matches one of the currently running sessions
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return null;

        return service.getTerminalSessionForHandle(sessionHandle);
    }

    /**
     * Close a session from the sessions list. An exited one is removed immediately, and a running one after the user
     * has confirmed to kill it and its process has ended.
     */
    public void closeSession(@Nullable TerminalSession session) {
        if (session == null) return;
        if (!session.isRunning()) {
            removeFinishedSession(session);
            return;
        }
        if (session.getPid() < 1) {
            // Like one that another app started in the background and that was never shown. It has no process yet, and
            // sending a signal to pid 0 would kill the process group of the app itself.
            mActivity.showToast(mActivity.getString(R.string.msg_session_not_started), true);
            return;
        }

        mActivity.showKillSessionDialog(() -> {
            if (session.isRunning()) {
                // Removed by onSessionFinished(), since a killed session would otherwise be kept to show its status.
                mClosingSessions.add(session);
                session.finishIfRunning();
            } else {
                // It exited while the dialog was shown.
                removeFinishedSession(session);
            }
        });
    }

    public void removeFinishedSession(TerminalSession finishedSession) {
        // Return pressed with finished session - remove it.
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;

        TerminalSession currentSession = mActivity.getCurrentSession();
        int index = service.removeTermuxSession(finishedSession);

        int size = service.getTermuxSessionsSize();
        if (size == 0) {
            // Reveal Start a shell when the last row was closed with the drawer open.
            DrawerLayout drawer = mActivity.getDrawer();
            if (drawer != null) drawer.closeDrawer(GravityCompat.START, false);
            mActivity.updateWorkspace();
            termuxSessionListNotifyUpdated();
        } else if (currentSession != finishedSession && service.getIndexOfSession(currentSession) >= 0) {
            // Another session was removed. Stay in the current one, but select its row again, which may have moved.
            setCurrentSession(currentSession);
        } else {
            if (index >= size) {
                index = size - 1;
            }
            TermuxSession termuxSession = service.getTermuxSession(index);
            if (termuxSession != null)
                setCurrentSession(termuxSession.getTerminalSession());
        }
    }

    public void termuxSessionListNotifyUpdated() {
        mActivity.termuxSessionListNotifyUpdated();
    }

    public void checkAndScrollToSession(TerminalSession session) {
        if (!mActivity.isVisible()) return;
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;

        final int indexOfSession = service.getIndexOfSession(session);
        if (indexOfSession < 0) return;
        final ListView termuxSessionsListView = mActivity.findViewById(R.id.terminal_sessions_list);
        if (termuxSessionsListView == null) return;

        termuxSessionsListView.setItemChecked(indexOfSession, true);
        // Delay is necessary otherwise sometimes scroll to newly added session does not happen
        long workspace = mActivity.getWorkspaceGeneration();
        termuxSessionsListView.postDelayed(() -> {
            if (!mActivity.isVisible() || workspace != mActivity.getWorkspaceGeneration() ||
                service != mActivity.getTermuxService() || session != mActivity.getCurrentSession()) return;
            int position = service.getIndexOfSession(session);
            if (position >= 0) termuxSessionsListView.smoothScrollToPosition(position);
        }, 1000);
    }


    String toToastTitle(TerminalSession session) {
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return null;

        final int indexOfSession = service.getIndexOfSession(session);
        if (indexOfSession < 0) return null;
        StringBuilder toastTitle = new StringBuilder(mActivity.getSessionDisplayName(session));
        String title = session.getTitle();
        if (!TextUtils.isEmpty(title) && !title.equals(session.mSessionName))
            toastTitle.append("\n").append(title);
        return toastTitle.toString();
    }


    public void checkForFontAndColors() {
        try {
            File fontFile = TermuxConstants.TERMUX_FONT_FILE;

            TerminalPalette.apply(mActivity);
            TerminalSession session = mActivity.getCurrentSession();
            if (session != null && session.getEmulator() != null) {
                session.getEmulator().mColors.reset();
            }
            updateBackgroundColor();

            final Typeface newTypeface = (fontFile.exists() && fontFile.length() > 0) ? Typeface.createFromFile(fontFile) : Typeface.MONOSPACE;
            mActivity.getTerminalView().setTypeface(newTypeface);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Error in checkForFontAndColors()", e);
        }
    }

    public void updateBackgroundColor() {
        if (!mActivity.isVisible()) return;
        TerminalSession session = mActivity.getCurrentSession();
        if (session != null && session.getEmulator() != null) {
            mActivity.getWindow().getDecorView().setBackgroundColor(session.getEmulator().mColors.mCurrentColors[TextStyle.COLOR_INDEX_BACKGROUND]);
        }
    }

}
