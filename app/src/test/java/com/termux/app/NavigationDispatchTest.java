package com.termux.app;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;

import com.termux.R;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.NavigationAction;
import com.termux.app.terminal.ShortcutBarController;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.EnumSet;

/**
 * Checks that the navigation actions reach their handlers. The activity is not created, since that would need the
 * service and bootstrap, so actions that use its clients can only be checked on a device.
 */
@RunWith(RobolectricTestRunner.class)
public class NavigationDispatchTest {

    private TermuxActivity mActivity;
    private ShortcutBarController mController;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(TermuxActivity.class).get();
        mController = new ShortcutBarController(mActivity);
    }

    @Test
    public void testEveryActionHasHandler() {
        Assert.assertEquals(EnumSet.allOf(NavigationAction.class), mController.getHandledActions());
    }

    private void assertStarts(NavigationAction action, Class<?> activityClass) {
        mController.run(action);
        Intent intent = Shadows.shadowOf(mActivity).getNextStartedActivity();
        Assert.assertNotNull(action.getId(), intent);
        Assert.assertNotNull(action.getId(), intent.getComponent());
        Assert.assertEquals(activityClass.getName(), intent.getComponent().getClassName());
    }

    @Test
    public void testActivities() {
        assertStarts(NavigationAction.SETTINGS, SettingsActivity.class);
        assertStarts(NavigationAction.HELP, HelpActivity.class);
    }

    /** The process must not be killed before this is confirmed. The session here never starts one. */
    @Test
    public void testKillProcessAsksForConfirmation() {
        TerminalSession session = new TerminalSession("/bin/false", "/", new String[0], new String[0], null, null);
        mActivity.mTerminalView = new TerminalView(mActivity, null);
        mActivity.mTerminalView.attachSession(session);

        mController.run(NavigationAction.KILL_PROCESS);
        ShadowLooper.idleMainLooper();

        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotNull(dialog);
        Assert.assertEquals(mActivity.getString(R.string.title_confirm_kill_process),
            String.valueOf(Shadows.shadowOf(dialog).getMessage()));

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertFalse(dialog.isShowing());
        Assert.assertTrue(session.isRunning());
        Assert.assertSame(session, mActivity.getCurrentSession());
    }

}
