package com.termux.app;

import android.app.Notification;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class WorkspaceLifecycleTest {

    @Test
    public void testThemeChangeRecreatesRestoredEmptyWorkspace() {
        ShadowApplication application = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        TermuxService service = Robolectric.buildService(TermuxService.class).create().get();
        Intent request = new Intent(RuntimeEnvironment.getApplication(), TermuxService.class);
        application.setComponentNameAndServiceForBindService(request.getComponent(), service.onBind(request));
        Bundle state = new Bundle();
        state.putBoolean("empty_workspace", true);
        ActivityController<TermuxActivity> controller = Robolectric.buildActivity(TermuxActivity.class)
            .create(state).start().resume();
        TermuxActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        Assert.assertTrue(application.getRegisteredReceivers().stream().anyMatch(receiver ->
            receiver.broadcastPermission == null &&
                receiver.intentFilter.hasAction(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE) &&
                receiver.intentFilter.hasAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS) &&
                receiver.intentFilter.hasAction(TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH)));
        Assert.assertTrue(activity.isWorkspaceReady());
        Assert.assertTrue(service.isTermuxSessionsEmpty());
        ThemeManager.selectTheme(activity, OmaTermTheme.TOKYO_NIGHT);
        ShadowLooper.idleMainLooper();
        Assert.assertNotSame(activity, controller.get());
        Assert.assertTrue(controller.get().isWorkspaceReady());
        Assert.assertTrue(service.isTermuxSessionsEmpty());

        controller.pause().stop().destroy();
    }

    @Test
    public void testDeferredActionIsCancelledOnStopAndRecreation() {
        ShadowApplication application = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        TermuxService service = Robolectric.buildService(TermuxService.class).create().get();
        Intent request = new Intent(RuntimeEnvironment.getApplication(), TermuxService.class);
        application.setComponentNameAndServiceForBindService(request.getComponent(), service.onBind(request));
        Bundle state = new Bundle();
        state.putBoolean("empty_workspace", true);
        ActivityController<TermuxActivity> controller = Robolectric.buildActivity(TermuxActivity.class)
            .create(state).start().resume().visible();
        ShadowLooper.idleMainLooper();

        AtomicInteger runs = new AtomicInteger();
        TermuxActivity first = controller.get();
        controller.windowFocusChanged(false);
        deferUntilFocused(first, runs);
        controller.pause().stop().restart().resume().visible().windowFocusChanged(true);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(0, runs.get());

        controller.windowFocusChanged(false);
        deferUntilFocused(first, runs);
        controller.recreate().visible().windowFocusChanged(true);
        ShadowLooper.idleMainLooper();
        Assert.assertNotSame(first, controller.get());
        Assert.assertEquals(0, runs.get());

        deferUntilFocused(controller.get(), runs);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(1, runs.get());
        controller.pause().stop().destroy();
    }

    private static void deferUntilFocused(TermuxActivity activity, AtomicInteger runs) {
        ReflectionHelpers.callInstanceMethod(activity.getShortcutBarController(), "runForCurrentWorkspace",
            ReflectionHelpers.ClassParameter.from(View.class, activity.getWindow().getDecorView()),
            ReflectionHelpers.ClassParameter.from(Runnable.class, runs::incrementAndGet));
    }

    @Test
    public void testNotificationActionsUseImmutablePendingIntents() {
        TermuxService service = Robolectric.buildService(TermuxService.class).create().get();
        Notification notification = Shadows.shadowOf(service).getLastForegroundNotification();
        Assert.assertTrue(Shadows.shadowOf(notification.contentIntent).isImmutable());
        Assert.assertEquals(2, notification.actions.length);
        Assert.assertTrue(Shadows.shadowOf(notification.actions[0].actionIntent).isImmutable());
        Assert.assertTrue(Shadows.shadowOf(notification.actions[1].actionIntent).isImmutable());
    }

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
