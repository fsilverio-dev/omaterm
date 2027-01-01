package com.termux.app;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;

import com.termux.R;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.NavigationAction;
import com.termux.app.terminal.ShortcutBarController;
import com.termux.app.terminal.TerminalFixtures;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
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
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;

/**
 * Checks that the navigation actions reach their handlers. The activity is not created, since that would need the
 * service and bootstrap, so only some of the actions that use its clients can be checked here.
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

    private void showSession(TerminalSession session) {
        mActivity.mTermuxTerminalViewClient = new TermuxTerminalViewClient(mActivity, null);
        mActivity.mTerminalView = new TerminalView(mActivity, null);
        mActivity.mTerminalView.setTerminalViewClient(mActivity.mTermuxTerminalViewClient);
        mActivity.mTerminalView.attachSession(session);
        // The view only sets it once it has a size.
        mActivity.mTerminalView.mEmulator = session == null ? null : session.getEmulator();
    }

    private void assertToast(int message) {
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(mActivity.getString(message), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void testCopyTranscript() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        showSession(session);
        mController.run(NavigationAction.COPY_TRANSCRIPT);
        assertToast(R.string.msg_transcript_empty);

        TerminalFixtures.append(session, "1\r\n2\r\n3\r\n4");
        mController.run(NavigationAction.COPY_TRANSCRIPT);
        assertToast(R.string.msg_transcript_copied);

        ClipboardManager clipboard = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        Assert.assertNotNull(clipboard.getPrimaryClip());
        Assert.assertEquals("1\n2\n3\n4", String.valueOf(clipboard.getPrimaryClip().getItemAt(0).getText()));
        Assert.assertNull("Must not open the share sheet", Shadows.shadowOf(mActivity).getNextStartedActivity());
    }

    @Test
    public void testPasteAndEnterAreSeparateTerminalInputs() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        showSession(session);
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        // Capture PTY input without starting a native process.
        ReflectionHelpers.setField(session, "mShellPid", 1);
        Object input = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");

        ClipboardManager clipboard = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("command", "echo hello"));
        mController.run(NavigationAction.PASTE);
        Assert.assertEquals("echo hello", readTerminalInput(input));

        mController.run(NavigationAction.ENTER);
        Assert.assertEquals("\r", readTerminalInput(input));
        Assert.assertEquals("echo hello", clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        Assert.assertFalse(mActivity.mTerminalView.hasFocus());
    }

    private static String readTerminalInput(Object input) {
        byte[] bytes = new byte[64];
        int length = ReflectionHelpers.callInstanceMethod(input, "read",
            ReflectionHelpers.ClassParameter.from(byte[].class, bytes),
            ReflectionHelpers.ClassParameter.from(boolean.class, false));
        return new String(bytes, 0, length, StandardCharsets.UTF_8);
    }

    @Test
    public void testEnterWithEmptyOrUnavailableWorkspace() throws Exception {
        showSession(null);
        mController.run(NavigationAction.ENTER);
        Assert.assertNull(mActivity.getCurrentSession());

        TerminalSession uninitialized = TerminalFixtures.createSessionWithoutEmulator();
        showSession(uninitialized);
        mController.run(NavigationAction.ENTER);
        Assert.assertSame(uninitialized, mActivity.getCurrentSession());

        TerminalSession finished = TerminalFixtures.createSession(20, 3, 100);
        ReflectionHelpers.setField(finished, "mShellPid", -1);
        showSession(finished);
        mController.run(NavigationAction.ENTER);
        Assert.assertSame(finished, mActivity.getCurrentSession());
    }

    private TermuxService registerSession(TerminalSession session, String executable, String... arguments)
        throws Exception {
        showSession(session);
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        TermuxService service = Robolectric.buildService(TermuxService.class).get();
        TermuxShellManager manager = new TermuxShellManager(mActivity);
        ReflectionHelpers.setField(service, "mShellManager", manager);
        mActivity.mTermuxService = service;
        ExecutionCommand command = new ExecutionCommand(0);
        command.executable = executable;
        command.arguments = arguments;
        Constructor<TermuxSession> constructor = TermuxSession.class.getDeclaredConstructor(TerminalSession.class,
            ExecutionCommand.class, TermuxSession.TermuxSessionClient.class, boolean.class);
        constructor.setAccessible(true);
        TermuxSession.TermuxSessionClient client = manager.mTermuxSessions::remove;
        manager.mTermuxSessions.add(constructor.newInstance(session, command, client, false));
        return service;
    }

    @Test
    public void testClearInLocalAndOrdinarySshShell() throws Exception {
        for (boolean remote : new boolean[]{false, true}) {
            TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
            TerminalFixtures.append(session, "1\r\n2\r\n3\r\n$ ");
            if (remote) registerSession(session, TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh",
                "ssh", "--", "host");
            else registerSession(session, "/system/bin/sh", "-sh");
            mActivity.mTerminalView.setTopRow(-1);
            Object input = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
            ClipboardManager clipboard = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("previous", "keep me"));

            mController.run(NavigationAction.CLEAR);
            Assert.assertEquals("clear\r", readTerminalInput(input));
            Assert.assertEquals("1\n2\n3\n$", session.getEmulator().getScreen().getTranscriptText());
            Assert.assertEquals(0, mActivity.mTerminalView.getTopRow());
            Assert.assertEquals(12345, session.getPid());
            Assert.assertSame(session, mActivity.getCurrentSession());
            Assert.assertFalse(mActivity.mTerminalView.hasFocus());
            Assert.assertEquals("keep me", clipboard.getPrimaryClip().getItemAt(0).getText().toString());

            // Simulate the application's clear sequence and the shell's new prompt.
            TerminalFixtures.append(session, "\033[3J\033[H\033[2J$ ");
            mController.run(NavigationAction.COPY_TRANSCRIPT);
            Assert.assertEquals("$", clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        }
    }

    @Test
    public void testClearSkipsManagedCliEvenWhenItsProcessIsSsh() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TermuxService service = registerSession(session, TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh",
            "ssh", "--", "host");
        ReflectionHelpers.callInstanceMethod(service.getCliWorkspace(), "register",
            ReflectionHelpers.ClassParameter.from(TerminalSession.class, session),
            ReflectionHelpers.ClassParameter.from(com.termux.app.terminal.WattsCommand.class, null));
        mController.run(NavigationAction.CLEAR);
        Assert.assertEquals("", readTerminalInput(ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue")));
        assertToast(R.string.msg_clear_shell_only);
    }

    @Test
    public void testClearSkipsAlternateScreen() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "old shell output\033[?1049h\033[Hvim");
        registerSession(session, "/system/bin/sh", "-sh");

        mController.run(NavigationAction.CLEAR);
        assertToast(R.string.msg_clear_shell_only);
        Assert.assertTrue(session.getEmulator().isAlternateBufferActive());
        Assert.assertEquals("vim", session.getEmulator().getScreen().getTranscriptText());
        Assert.assertEquals("", readTerminalInput(ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue")));
    }

    @Test
    public void testUnavailableSession() {
        for (TerminalSession session : new TerminalSession[]{null, TerminalFixtures.createSessionWithoutEmulator()}) {
            showSession(session);
            for (NavigationAction action : new NavigationAction[]{NavigationAction.COPY_TRANSCRIPT, NavigationAction.CLEAR}) {
                ShadowToast.reset();
                mController.run(action);
                assertToast(R.string.msg_session_unavailable);
            }
        }
    }

}
