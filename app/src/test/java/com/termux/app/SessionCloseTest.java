package com.termux.app;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.DragEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.termux.R;
import com.termux.app.terminal.LauncherSettings;
import com.termux.app.terminal.NavigationAction;
import com.termux.app.terminal.ShortcutBarController;
import com.termux.app.terminal.SshDestination;
import com.termux.app.terminal.TerminalFixtures;
import com.termux.app.terminal.TermuxSessionsListViewController;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.shared.view.KeyboardUtils;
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
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowInputMethodManager;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import java.util.List;

/**
 * Checks session navigation and input with a simulated terminal process. The sessions have no process, so killing one is not tested, and only
 * the state of the process is simulated.
 */
@RunWith(RobolectricTestRunner.class)
public class SessionCloseTest {

    private static final int RUNNING_PID = 12345;
    private static final int EXITED = -1;

    private TermuxShellManager mShellManager;
    private TermuxActivity mActivity;
    private ActivityController<TermuxActivity> mActivityController;
    private TermuxTerminalSessionActivityClient mClient;

    @Before
    public void setUp() throws Exception {
        mActivityController = Robolectric.buildActivity(TermuxActivity.class);
        mActivity = mActivityController.get();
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
        return addSession(TerminalFixtures.createSessionWithoutEmulator(), pid);
    }

    private TerminalSession addSession(TerminalSession session, int pid) throws Exception {
        setPid(session, pid);
        Constructor<TermuxSession> constructor = TermuxSession.class.getDeclaredConstructor(TerminalSession.class,
            ExecutionCommand.class, TermuxSession.TermuxSessionClient.class, boolean.class);
        constructor.setAccessible(true);
        TermuxSession.TermuxSessionClient client = mShellManager.mTermuxSessions::remove;
        mShellManager.mTermuxSessions.add(constructor.newInstance(session, new ExecutionCommand(0), client, false));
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
    public void testReorderRenumbersRowsAndHeaderWithoutSwitchingSessions() throws Exception {
        mActivity.setContentView(R.layout.activity_termux);
        TerminalSession shell = addSession(RUNNING_PID);
        shell.mSessionName = mActivity.getString(R.string.session_name_shell);
        TerminalSession codex = addSession(RUNNING_PID);
        codex.mSessionName = "Codex · watts@thinkpad";
        TerminalSession custom = addSession(RUNNING_PID);
        custom.mSessionName = "Shell [1]";
        mActivity.mTerminalView.attachSession(codex);
        Assert.assertEquals("[2] Codex · watts@thinkpad", mActivity.getSessionDisplayName(codex));

        TermuxSession moved = mShellManager.mTermuxSessions.get(2);
        ReflectionHelpers.callInstanceMethod(mActivity, "setTermuxSessionsListView");
        ListView list = mActivity.findViewById(R.id.terminal_sessions_list);
        list.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 360, 600);
        DragEvent drop = ReflectionHelpers.newInstance(DragEvent.class);
        ReflectionHelpers.setField(drop, "mAction", DragEvent.ACTION_DROP);
        ReflectionHelpers.setField(drop, "mLocalState", moved);
        ReflectionHelpers.setField(drop, "mX", 10f);
        ReflectionHelpers.setField(drop, "mY", list.getChildAt(0).getTop() + 10f);
        TermuxSessionsListViewController controller = (TermuxSessionsListViewController) list.getAdapter();
        Assert.assertTrue(controller.onDrag(list, drop));
        assertSessions(custom, shell, codex);
        Assert.assertSame(codex, mActivity.getCurrentSession());
        Assert.assertEquals("[1] Shell [1]", mActivity.getSessionDisplayName(custom));
        Assert.assertEquals("[2] Termux Shell", mActivity.getSessionDisplayName(shell));
        Assert.assertEquals("[3] Codex · watts@thinkpad", mActivity.getSessionDisplayName(codex));
        TextView header = mActivity.findViewById(R.id.workspace_name);
        Assert.assertEquals("[3] Codex · watts@thinkpad", header.getText().toString());
        TextView row = getRow(2).findViewById(R.id.session_title);
        Assert.assertEquals(header.getText().toString(), row.getText().toString());
        Assert.assertEquals(2, list.getCheckedItemPosition());
        Assert.assertFalse(mActivity.mTermuxService.moveTermuxSession(moved, -1));

        setPid(custom, EXITED);
        clickClose(getRow(0));
        assertSessions(shell, codex);
        Assert.assertEquals("[1] Termux Shell", mActivity.getSessionDisplayName(shell));
    }

    @Test
    @Config(sdk = {28, 33})
    public void testSidebarTouchOpensConfirmationForInactiveRow() throws Exception {
        mActivity.setContentView(R.layout.activity_termux);
        TerminalSession first = addSession(RUNNING_PID);
        TerminalSession second = addSession(RUNNING_PID);
        mActivity.mTerminalView.attachSession(second);
        ListView list = mActivity.findViewById(R.id.terminal_sessions_list);
        TermuxSessionsListViewController controller =
            new TermuxSessionsListViewController(mActivity, mShellManager.mTermuxSessions);
        list.setAdapter(controller);
        list.setOnItemClickListener(controller);
        mActivityController.visible();
        View drawer = mActivity.getDrawer();
        mActivity.getDrawer().openDrawer(mActivity.findViewById(R.id.left_drawer), false);
        drawer.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY));
        drawer.layout(0, 0, 400, 700);

        View row = list.getChildAt(0);
        View close = row.findViewById(R.id.session_close);
        int x = list.getLeft() + row.getLeft() + close.getLeft() + close.getWidth() / 2;
        int y = list.getTop() + row.getTop() + close.getTop() + close.getHeight() / 2;
        Assert.assertTrue(close.isAttachedToWindow());
        long time = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(time, time, action, x, y, 0);
            drawer.dispatchTouchEvent(event);
            event.recycle();
        }
        ShadowLooper.idleMainLooper();
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertNotNull(dialog);
        Assert.assertSame(second, mActivity.getCurrentSession());
        assertSessions(first, second);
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

    @Test
    public void testConfirmedCloseRemovesOnlyTheTargetAfterProcessExit() throws Exception {
        mActivity.setContentView(R.layout.activity_termux);
        TerminalSession first = addSession(Integer.MAX_VALUE);
        TerminalSession second = addSession(Integer.MAX_VALUE);
        mActivity.mTerminalView.attachSession(second);

        confirmCloseRow(0, first);
        assertSessions(second);
        Assert.assertSame(second, mActivity.getCurrentSession());
        Assert.assertTrue(second.isRunning());

        TerminalSession third = addSession(Integer.MAX_VALUE);
        confirmCloseRow(0, second);
        assertSessions(third);
        Assert.assertSame(third, mActivity.getCurrentSession());

        mActivity.getDrawer().openDrawer(mActivity.findViewById(R.id.left_drawer), false);
        confirmCloseRow(0, third);
        assertSessions();
        Assert.assertFalse(mActivity.getDrawer().isDrawerOpen(mActivity.findViewById(R.id.left_drawer)));
        Assert.assertEquals(View.VISIBLE, mActivity.findViewById(R.id.empty_workspace).getVisibility());
        Assert.assertFalse(mActivity.isFinishing());
    }

    private void confirmCloseRow(int position, TerminalSession target) throws Exception {
        clickClose(getRow(position));
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        Assert.assertTrue(dialog.isShowing());
        // Use an impossible PID and simulate the asynchronous process exit after confirmation.
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertNotNull(mActivity.mTermuxService.getTermuxSessionForTerminalSession(target));
        setPid(target, EXITED);
        ReflectionHelpers.setField(target, "mShellExitStatus", -9);
        mClient.onSessionFinished(target);
    }

    @Test
    public void testResumeSshUsesLaunchIdentityAndPrefersTheCurrentMatch() throws Exception {
        mActivity.setContentView(R.layout.activity_termux);
        TerminalSession first = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        setSshCommand("me@thinkpad:2222");
        TerminalFixtures.append(first, "original transcript");
        TerminalSession last = addSsh(RUNNING_PID, "me@thinkpad:2222");
        TerminalSession otherHost = addSsh(RUNNING_PID, "me@desktop:2222");
        TerminalSession otherPort = addSsh(RUNNING_PID, "me@thinkpad:2223");
        TerminalSession otherUser = addSsh(RUNNING_PID, "other@thinkpad:2222");
        TerminalSession exited = addSsh(EXITED, "me@thinkpad:2222");
        first.mSessionName = "Renamed work";
        mClient.setCurrentSession(first);
        SshDestination destination = SshDestination.parse("me@thinkpad:2222");

        LauncherSettings settings = new LauncherSettings(mActivity);
        settings.addSavedHost(destination);
        settings.setDefaultSshHost(destination);
        ShortcutBarController shortcuts = new ShortcutBarController(mActivity);

        shortcuts.run(NavigationAction.SSH);
        shortcuts.run(NavigationAction.SSH);
        Assert.assertSame(first, mActivity.getCurrentSession());
        Assert.assertEquals("Renamed work", first.mSessionName);
        Assert.assertEquals("original transcript", first.getEmulator().getScreen().getTranscriptText().trim());
        assertSessions(first, last, otherHost, otherPort, otherUser, exited);

        mClient.setCurrentSession(otherHost);
        shortcuts.run(NavigationAction.SSH);
        Assert.assertSame(last, mActivity.getCurrentSession());
        Assert.assertTrue(mClient.resumeSshSession(SshDestination.parse("me@desktop:2222")));
        Assert.assertSame(otherHost, mActivity.getCurrentSession());

        setPid(first, EXITED);
        setPid(last, EXITED);
        TerminalSession cli = addSession(RUNNING_PID);
        ExecutionCommand cliCommand = mShellManager.mTermuxSessions
            .get(mShellManager.mTermuxSessions.size() - 1).getExecutionCommand();
        cliCommand.executable = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh";
        cliCommand.arguments = new String[]{"ssh", "-t", "-p", "2222", "--", "me@thinkpad", "exec codex"};
        Assert.assertTrue(cli.isRunning());
        Assert.assertFalse(mClient.resumeSshSession(destination));
        Assert.assertSame(otherHost, mActivity.getCurrentSession());
    }

    private TerminalSession addSsh(int pid, String host) throws Exception {
        return addSsh(TerminalFixtures.createSessionWithoutEmulator(), pid, host);
    }

    private TerminalSession addSsh(TerminalSession terminal, int pid, String host) throws Exception {
        TerminalSession session = addSession(terminal, pid);
        setSshCommand(host);
        return session;
    }

    private void setSshCommand(String host) {
        ExecutionCommand command = mShellManager.mTermuxSessions
            .get(mShellManager.mTermuxSessions.size() - 1).getExecutionCommand();
        command.executable = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh";
        String[] arguments = SshDestination.parse(host).toArguments();
        command.arguments = new String[arguments.length + 1];
        command.arguments[0] = "ssh";
        System.arraycopy(arguments, 0, command.arguments, 1, arguments.length);
    }

    private TerminalSession addShell(int pid) throws Exception {
        return addShell(TerminalFixtures.createSessionWithoutEmulator(), pid);
    }

    private TerminalSession addShell(TerminalSession terminal, int pid) throws Exception {
        TerminalSession session = addSession(terminal, pid);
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

    @Implements(className = "com.termux.terminal.JNI", isInAndroidSdk = false)
    public static class ShadowTerminalPty {
        @Implementation
        protected static void __staticInitializer__() {}

        @Implementation
        protected static void setPtyWindowSize(int fd, int rows, int columns, int cellWidth, int cellHeight) {}
    }

    private ShadowInputMethodManager setUpKeyboardWorkspace() {
        mActivity.setContentView(R.layout.activity_termux);
        ReflectionHelpers.setField(mActivity, "mPreferences", TermuxAppSharedPreferences.build(mActivity));
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        mActivity.getPreferences().setSoftKeyboardEnabled(true);
        TerminalView terminal = mActivity.findViewById(R.id.terminal_view);
        mActivity.mTerminalView = terminal;
        terminal.setTerminalViewClient(mActivity.mTermuxTerminalViewClient);
        terminal.setTextSize(16);
        Object renderer = ReflectionHelpers.getField(terminal, "mRenderer");
        ReflectionHelpers.setField(renderer, "mFontWidth", 10f);
        ReflectionHelpers.setField(renderer, "mFontLineSpacing", 20);
        mActivityController.visible();
        ReflectionHelpers.setField(mActivity, "mIsVisible", true);
        mActivityController.windowFocusChanged(true);
        return Shadows.shadowOf((InputMethodManager) mActivity.getSystemService(Context.INPUT_METHOD_SERVICE));
    }

    private void dispatchTerminalTap(int source) {
        long time = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(time, time, action, 10, 20, 0);
            event.setSource(source);
            mActivity.mTerminalView.dispatchTouchEvent(event);
            event.recycle();
        }
    }

    private void tapTerminal(int source) {
        dispatchTerminalTap(source);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
    }

    private static String drainInput(TerminalSession session) {
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        byte[] bytes = new byte[4096];
        int length = ReflectionHelpers.callInstanceMethod(queue, "read",
            ClassParameter.from(byte[].class, bytes), ClassParameter.from(boolean.class, false));
        return new String(bytes, 0, length, StandardCharsets.UTF_8);
    }

    @Test
    @Config(shadows = ShadowTerminalPty.class)
    public void testTerminalTouchOpensImeWithOrWithoutMouseReporting() throws Exception {
        ShadowInputMethodManager ime = setUpKeyboardWorkspace();
        TerminalSession session = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        mClient.setCurrentSession(session);
        tapTerminal(InputDevice.SOURCE_MOUSE);
        Assert.assertFalse(ime.isSoftInputVisible());
        tapTerminal(InputDevice.SOURCE_TOUCHSCREEN);
        Assert.assertTrue(ime.isSoftInputVisible());

        ((InputMethodManager) mActivity.getSystemService(Context.INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(mActivity.mTerminalView.getWindowToken(), 0);
        TerminalFixtures.append(session, "\033[?1000h\033[?1006h");
        Assert.assertTrue(session.getEmulator().isMouseTrackingActive());
        tapTerminal(InputDevice.SOURCE_TOUCHSCREEN);
        Assert.assertEquals("Touch must still report a press and release",
            2, drainInput(session).split("\\x1b", -1).length - 1);
        Assert.assertTrue("Mouse reporting must not block the IME", ime.isSoftInputVisible());
        KeyboardUtils.disableSoftKeyboard(mActivity, mActivity.mTerminalView);
        tapTerminal(InputDevice.SOURCE_TOUCHSCREEN);
        Assert.assertFalse("A tap must respect the disabled keyboard setting", ime.isSoftInputVisible());
    }

    @Test
    @Config(shadows = ShadowTerminalPty.class)
    public void testNavigationAndSessionFocusDoNotOpenIme() throws Exception {
        ShadowInputMethodManager ime = setUpKeyboardWorkspace();
        TerminalSession shell = addShell(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        TerminalSession ssh = addSsh(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID, "me@thinkpad:2222");
        TerminalSession cli = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        TerminalFixtures.append(shell, "local draft");
        TerminalFixtures.append(ssh, "remote draft");
        LauncherSettings settings = new LauncherSettings(mActivity);
        SshDestination destination = SshDestination.parse("me@thinkpad:2222");
        settings.addSavedHost(destination);
        settings.setDefaultSshHost(destination);
        TerminalFixtures.selectCliSession(mActivity.mTermuxService.getCliWorkspace(), cli, settings, destination);
        new ShortcutBarController(mActivity).onCreate();

        mClient.setCurrentSession(shell);
        mActivity.mTermuxTerminalViewClient.onResume();
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse("Resume must leave the keyboard hidden", ime.isSoftInputVisible());

        View shortcut = mActivity.findViewById(R.id.shortcut_ssh);
        shortcut.setFocusableInTouchMode(true);
        Assert.assertTrue(shortcut.requestFocus());
        Assert.assertTrue(mActivity.mTerminalView.requestFocus());
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
        mActivity.findViewById(R.id.shortcut_sessions).performClick();
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
        mActivity.getDrawer().closeDrawer(mActivity.findViewById(R.id.left_drawer), false);
        mActivity.findViewById(R.id.shortcut_ssh).performClick();
        Assert.assertSame(ssh, mActivity.getCurrentSession());
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
        // Single-tap confirmation is deferred. Switching workspaces must discard that pending tap.
        dispatchTerminalTap(InputDevice.SOURCE_TOUCHSCREEN);
        mActivity.findViewById(R.id.shortcut_watts).performClick();
        Assert.assertSame(cli, mActivity.getCurrentSession());
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
        tapTerminal(InputDevice.SOURCE_TOUCHSCREEN);
        Assert.assertTrue("The new session still accepts its own tap", ime.isSoftInputVisible());
        KeyboardUtils.hideSoftKeyboard(mActivity, mActivity.mTerminalView);
        mActivity.findViewById(R.id.shortcut_shell).performClick();
        Assert.assertSame(shell, mActivity.getCurrentSession());
        assertSessions(shell, ssh, cli);
        Assert.assertEquals("local draft", shell.getEmulator().getScreen().getTranscriptText().trim());
        Assert.assertEquals("remote draft", ssh.getEmulator().getScreen().getTranscriptText().trim());
        Assert.assertEquals("", drainInput(shell));
        Assert.assertEquals("", drainInput(ssh));
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
    }

    @Test
    @Config(shadows = ShadowTerminalPty.class)
    public void testManualKeyboardPasteAndEnterAndEmptyWorkspace() throws Exception {
        ShadowInputMethodManager ime = setUpKeyboardWorkspace();
        ShortcutBarController shortcuts = new ShortcutBarController(mActivity);
        mActivity.updateWorkspace();
        tapTerminal(InputDevice.SOURCE_TOUCHSCREEN);
        shortcuts.run(NavigationAction.KEYBOARD);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());

        TerminalSession session = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        mClient.setCurrentSession(session);
        ClipboardManager clipboard = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("test", "draft"));
        shortcuts.run(NavigationAction.PASTE);
        Assert.assertEquals("draft", drainInput(session));
        shortcuts.run(NavigationAction.ENTER);
        Assert.assertEquals("\r", drainInput(session));
        Assert.assertFalse(ime.isSoftInputVisible());

        mActivityController.windowFocusChanged(false);
        shortcuts.run(NavigationAction.KEYBOARD);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
        mActivityController.windowFocusChanged(true);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertTrue(ime.isSoftInputVisible());
        shortcuts.run(NavigationAction.KEYBOARD);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
    }

    @Test
    @Config(shadows = ShadowTerminalPty.class)
    public void testKeyboardActionExpiresAfterSwitchingAwayAndBack() throws Exception {
        ShadowInputMethodManager ime = setUpKeyboardWorkspace();
        ShortcutBarController shortcuts = new ShortcutBarController(mActivity);
        ReflectionHelpers.setField(mActivity, "mShortcutBarController", shortcuts);
        TerminalSession first = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        TerminalSession second = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        mClient.setCurrentSession(first);

        mActivityController.windowFocusChanged(false);
        shortcuts.run(NavigationAction.KEYBOARD);
        mClient.setCurrentSession(second);
        mClient.setCurrentSession(first);
        mActivityController.windowFocusChanged(true);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
    }

    @Test
    @Config(shadows = ShadowTerminalPty.class)
    public void testDelayedKeyboardShowIsCancelledOnSessionSwitchAndRunsForFreshAction() throws Exception {
        ShadowInputMethodManager ime = setUpKeyboardWorkspace();
        ShortcutBarController shortcuts = new ShortcutBarController(mActivity);
        ReflectionHelpers.setField(mActivity, "mShortcutBarController", shortcuts);
        TerminalSession first = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        TerminalSession second = addSession(TerminalFixtures.createSession(80, 24, 100), RUNNING_PID);
        mClient.setCurrentSession(first);
        Object sharedProperties = ReflectionHelpers.getField(mActivity.getProperties(), "mSharedProperties");
        java.util.Map<String, Object> properties = ReflectionHelpers.getField(sharedProperties, "mMap");
        properties.put("soft-keyboard-toggle-behaviour", "enable/disable");

        scheduleDelayedKeyboardShow(shortcuts);
        mClient.setCurrentSession(second);
        mClient.setCurrentSession(first);
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());

        scheduleDelayedKeyboardShow(shortcuts);
        ShadowLooper.idleMainLooper(499, TimeUnit.MILLISECONDS);
        Assert.assertFalse(ime.isSoftInputVisible());
        ShadowLooper.idleMainLooper(1, TimeUnit.MILLISECONDS);
        Assert.assertTrue(ime.isSoftInputVisible());
    }

    private void scheduleDelayedKeyboardShow(ShortcutBarController shortcuts) {
        KeyboardUtils.disableSoftKeyboard(mActivity, mActivity.mTerminalView);
        ReflectionHelpers.setField(mActivity.mTermuxTerminalViewClient, "mShowSoftKeyboardWithDelayOnce", true);
        shortcuts.run(NavigationAction.KEYBOARD);
        ShadowLooper.idleMainLooper();
        Assert.assertNotNull(ReflectionHelpers.getField(mActivity.mTermuxTerminalViewClient, "mPendingKeyboardShow"));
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
