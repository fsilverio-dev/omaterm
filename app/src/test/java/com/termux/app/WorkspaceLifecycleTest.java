package com.termux.app;

import android.content.Intent;

import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.shared.termux.TermuxConstants;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;

@RunWith(RobolectricTestRunner.class)
public class WorkspaceLifecycleTest {

    @Test
    public void testIdleCleanupKeepsWorkspaceOpenUntilExplicitExit() {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        TermuxService service = Robolectric.buildService(TermuxService.class).create().get();
        service.setTermuxTerminalSessionClient(new TermuxTerminalSessionActivityClient(activity));

        // The last-session removal and background task completion share this idle cleanup.
        service.onTermuxSessionExited(null);
        Assert.assertTrue(Shadows.shadowOf(service).isForegroundStopped());
        Assert.assertTrue(Shadows.shadowOf(service).isStoppedBySelf());
        Assert.assertFalse(service.wantsToStop());
        Assert.assertFalse(activity.isFinishing());

        Intent exit = new Intent(activity, TermuxService.class)
            .setAction(TermuxConstants.TERMUX_APP.TERMUX_SERVICE.ACTION_STOP_SERVICE);
        service.onStartCommand(exit, 0, 1);
        Assert.assertTrue(service.wantsToStop());
        Assert.assertTrue(activity.isFinishing());
    }
}
