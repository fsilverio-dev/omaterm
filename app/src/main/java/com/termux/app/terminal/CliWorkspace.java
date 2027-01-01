package com.termux.app.terminal;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import com.termux.terminal.TerminalSession;

import java.util.LinkedHashMap;
import java.util.Map;

/** Launcher-managed sessions and the selected CLI session, scoped to the terminal service. Main thread only. */
public final class CliWorkspace {

    // SSH and the PTY report startup failures asynchronously. Give immediate exits time
    // to be reported before saving a new default. SSH has no provider readiness signal.
    static final long STARTUP_GRACE_MS = 2000;

    private static final class Launch {
        final WattsCommand command;
        final long startedAt = SystemClock.uptimeMillis();
        @Nullable Runnable rollbackDefault;

        Launch(WattsCommand command) {
            this.command = command;
        }
    }

    private final Map<TerminalSession, Launch> mCommands = new LinkedHashMap<>();
    @Nullable private TerminalSession mSelected;
    @Nullable private Object mSelectionRevision;
    @Nullable private Object mSelection;

    void register(TerminalSession session, WattsCommand command) {
        mCommands.put(session, new Launch(command));
    }

    @Nullable
    TerminalSession findRunning(WattsCommand command) {
        for (Map.Entry<TerminalSession, Launch> entry : mCommands.entrySet()) {
            if (entry.getKey().isRunning() && command.sameCommand(entry.getValue().command)) return entry.getKey();
        }
        return null;
    }

    @Nullable
    TerminalSession findRunningRemote(CliProfile profile) {
        if (!profile.isValid() || profile.mode != LauncherSettings.LaunchMode.CLOUD) return null;
        for (Map.Entry<TerminalSession, Launch> entry : mCommands.entrySet()) {
            WattsCommand command = entry.getValue().command;
            if (entry.getKey().isRunning() && command.remoteHost != null && profile.id.equals(command.profileId) &&
                command.sameCommand(WattsCommand.forProfile(profile, command.remoteHost))) return entry.getKey();
        }
        return null;
    }

    @Nullable
    TerminalSession getSelected() {
        if (mSelectionRevision != LauncherSettings.launchModeRevision ||
            mSelected == null || !mSelected.isRunning()) return null;
        return mSelected;
    }

    void select(@Nullable TerminalSession session, CliProfile profile, LauncherSettings settings, boolean remember) {
        Launch launch = mCommands.get(session);
        if (launch == null || !session.isRunning()) return;

        mSelected = session;
        mSelectionRevision = LauncherSettings.launchModeRevision;
        Object selection = new Object();
        mSelection = selection;
        if (!remember) return;

        Runnable persist = () -> {
            if (mSelection != selection || getSelected() != session || session.getPid() <= 0) return;
            Runnable rollback = settings.rememberProfile(profile, settings.availableCliHost(profile));
            if (rollback != null) launch.rollbackDefault = rollback;
        };
        long remaining = launch.startedAt + STARTUP_GRACE_MS - SystemClock.uptimeMillis();
        if (remaining > 0)
            new Handler(Looper.getMainLooper()).postDelayed(persist, remaining);
        else
            persist.run();
    }

    void onFinished(TerminalSession session) {
        if (mSelected == session) mSelected = null;
        Launch launch = mCommands.get(session);
        if (launch == null || launch.rollbackDefault == null) return;

        // A slow SSH failure can arrive after the grace period. The terminal cannot tell
        // startup errors from later nonzero program exits, so restore the prior default.
        if (session.getExitStatus() > 0) launch.rollbackDefault.run();
        launch.rollbackDefault = null;
    }

    @Nullable
    SshDestination remoteHost(TerminalSession session) {
        Launch launch = mCommands.get(session);
        return launch == null ? null : launch.command.remoteHost;
    }

    boolean manages(TerminalSession session) {
        return mCommands.containsKey(session);
    }

    public void remove(TerminalSession session) {
        mCommands.remove(session);
        if (mSelected == session) mSelected = null;
    }

    public void clear() {
        mCommands.clear();
        mSelected = null;
    }
}
