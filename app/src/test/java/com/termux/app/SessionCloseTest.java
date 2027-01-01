package com.termux.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.FrameLayout;

import com.termux.R;
import com.termux.app.terminal.TerminalFixtures;
import com.termux.app.terminal.TermuxSessionsListViewController;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks the close buttons of the sessions list. The sessions have no process, so killing one is not tested, and only
 * the state of the process is simulated.
 */
@RunWith(RobolectricTestRunner.class)
public class SessionCloseTest {

    private static final int RUNNING_PID = 12345;
    private static final int EXITED = -1;

    private final List<TerminalSession> mSessions = new ArrayList<>();
    private TermuxShellManager mShellManager;
    private TermuxActivity mActivity;
    private TermuxTerminalSessionActivityClient mClient;

    @Before
    public void setUp() throws Exception {
        mActivity = Robolectric.buildActivity(TermuxActivity.class).get();
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);

        // The service is not created, since that would need a notification.
        mShellManager = new TermuxShellManager(mActivity);
        TermuxService service = Robolectric.buildService(TermuxService.class).get();
        setField(TermuxService.class, service, "mShellManager", mShellManager);
        mActivity.mTermuxService = service;

        mClient = new TermuxTerminalSessionActivityClient(mActivity);
        mActivity.mTermuxTerminalSessionActivityClient = mClient;
        mActivity.mTermuxTerminalViewClient = new TermuxTerminalViewClient(mActivity, mClient);
        mActivity.mTerminalView = new TerminalView(mActivity, null);
        mActivity.mTerminalView.setTerminalViewClient(mActivity.mTermuxTerminalViewClient);
    }

    @After
    public void tearDown() {
        ShadowToast.reset();
    }

    private static void setField(Class<?> type, Object object, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static void setPid(TerminalSession session, int pid) throws Exception {
        setField(TerminalSession.class, session, "mShellPid", pid);
    }

    private TerminalSession addSession(int pid) throws Exception {
        TerminalSession session = TerminalFixtures.createSessionWithoutEmulator();
        setPid(session, pid);
        Constructor<TermuxSession> constructor = TermuxSession.class.getDeclaredConstructor(TerminalSession.class,
            ExecutionCommand.class, TermuxSession.TermuxSessionClient.class, boolean.class);
        constructor.setAccessible(true);
        TermuxSession.TermuxSessionClient client = mShellManager.mTermuxSessions::remove;
        mShellManager.mTermuxSessions.add(constructor.newInstance(session, new ExecutionCommand(0), client, false));
        mSessions.add(session);
        return session;
    }

    private void assertSessions(TerminalSession... expected) {
        List<TerminalSession> actual = new ArrayList<>();
        for (TermuxSession session : mShellManager.mTermuxSessions) actual.add(session.getTerminalSession());
        Assert.assertArrayEquals(expected, actual.toArray());
    }

    private View getRow(int position) {
        TermuxSessionsListViewController controller =
            new TermuxSessionsListViewController(mActivity, mShellManager.mTermuxSessions);
        return controller.getView(position, null, new FrameLayout(mActivity));
    }

    private static void clickClose(View row) {
        row.findViewById(R.id.session_close).performClick();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void testRow() throws Exception {
        addSession(RUNNING_PID).mSessionName = "work";
        View row = getRow(0);
        View close = row.findViewById(R.id.session_close);
        Assert.assertEquals(View.VISIBLE, close.getVisibility());
        Assert.assertEquals("Close session [1] work", String.valueOf(close.getContentDescription()));
        Assert.assertFalse("The list must still handle taps on the row", row.hasFocusable());
    }

    @Test
    public void testExitedSessionIsClosedImmediately() throws Exception {
        TerminalSession first = addSession(EXITED);
        TerminalSession second = addSession(RUNNING_PID);
        TerminalSession third = addSession(RUNNING_PID);
        mActivity.mTerminalView.attachSession(third);

        clickClose(getRow(0));
        Assert.assertNull("Must not ask", ShadowAlertDialog.getLatestAlertDialog());
        assertSessions(second, third);
        Assert.assertSame("Stays in the current session", third, mActivity.getCurrentSession());
        Assert.assertNotSame(first, mActivity.getCurrentSession());
    }

    @Test
    public void testClosingTheCurrentSessionSelectsItsNeighbour() throws Exception {
        TerminalSession first = addSession(RUNNING_PID);
        TerminalSession second = addSession(EXITED);
        TerminalSession third = addSession(EXITED);
        mActivity.mTerminalView.attachSession(second);

        clickClose(getRow(1));
        assertSessions(first, third);
        Assert.assertSame(third, mActivity.getCurrentSession());

        clickClose(getRow(1));
        assertSessions(first);
        Assert.assertSame("The last one was closed", first, mActivity.getCurrentSession());
        Assert.assertFalse(mActivity.isFinishing());
    }

    @Test
    public void testRunningSessionNeedsConfirmation() throws Exception {
        TerminalSession first = addSession(RUNNING_PID);
        TerminalSession second = addSession(RUNNING_PID);
        mActivity.mTerminalView.attachSession(second);

        clickClose(getRow(0));
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotNull(dialog);
        Assert.assertEquals(mActivity.getString(R.string.title_confirm_kill_process),
            String.valueOf(Shadows.shadowOf(dialog).getMessage()));
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertSessions(first, second);
        Assert.assertTrue(first.isRunning());

        // It exits while the next dialog is shown, so there is nothing to kill.
        clickClose(getRow(0));
        dialog = ShadowAlertDialog.getLatestAlertDialog();
        setPid(first, EXITED);
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertSessions(second);
        Assert.assertSame(second, mActivity.getCurrentSession());
    }

    @Test
    public void testClosingTheLastSessionKeepsTheActivity() throws Exception {
        TerminalSession session = addSession(EXITED);
        mActivity.mTerminalView.attachSession(session);

        clickClose(getRow(0));
        assertSessions();
        Assert.assertNull(mActivity.getCurrentSession());
        Assert.assertEquals(View.INVISIBLE, mActivity.mTerminalView.getVisibility());
        Assert.assertFalse(mActivity.isFinishing());
    }

    private TerminalSession addShell(int pid) throws Exception {
        TerminalSession session = addSession(pid);
        mShellManager.mTermuxSessions.get(mShellManager.mTermuxSessions.size() - 1)
            .getExecutionCommand().arguments = new String[]{"-bash"};
        return session;
    }

    @Test
    public void testShellResumesTheMostRecentlyUsedLocalShell() throws Exception {
        mActivity.setContentView(R.layout.activity_termux);
        TerminalSession first = addShell(RUNNING_PID);
        TerminalSession second = addShell(RUNNING_PID);
        TerminalSession command = addSession(RUNNING_PID);

        mClient.setCurrentSession(second);
        mClient.setCurrentSession(first);
        mClient.setCurrentSession(command);
        mClient.openLocalShell();
        Assert.assertSame(first, mActivity.getCurrentSession());
        assertSessions(first, second, command);

        // An exited shell is not resumed.
        setPid(first, EXITED);
        mClient.setCurrentSession(command);
        mClient.openLocalShell();
        Assert.assertSame(second, mActivity.getCurrentSession());
    }

    /** Pid 0 must never be killed, since that is the process group of the app. */
    @Test
    public void testSessionWithoutProcessIsKept() throws Exception {
        TerminalSession session = addSession(0);
        clickClose(getRow(0));
        Assert.assertNull(ShadowAlertDialog.getLatestAlertDialog());
        Assert.assertEquals(mActivity.getString(R.string.msg_session_not_started), ShadowToast.getTextOfLatestToast());
        assertSessions(session);
    }

}
