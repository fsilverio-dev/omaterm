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

    @Test
    public void testClear() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "1\r\n2\r\n3\r\n$ ");
        TerminalSession other = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(other, "other session");
        showSession(session);
        mActivity.mTerminalView.setTopRow(-1);
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        Object input = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        String handle = session.mHandle;
        ClipboardManager clipboard = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("previous", "keep me"));

        mController.run(NavigationAction.CLEAR);
        Assert.assertEquals("", session.getEmulator().getScreen().getTranscriptText());
        Assert.assertEquals(0, session.getEmulator().getScreen().getActiveTranscriptRows());
        Assert.assertEquals(0, mActivity.mTerminalView.getTopRow());
        Assert.assertTrue(session.isRunning());
        Assert.assertEquals(12345, session.getPid());
        Assert.assertEquals(handle, session.mHandle);
        Assert.assertSame(session, mActivity.getCurrentSession());
        Assert.assertEquals("", readTerminalInput(input));
        Assert.assertEquals("keep me", clipboard.getPrimaryClip().getItemAt(0).getText().toString());

        mController.run(NavigationAction.COPY_TRANSCRIPT);
        assertToast(R.string.msg_transcript_empty);
        Assert.assertEquals("keep me", clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        TerminalFixtures.append(session, "\r\nnew output");
        mController.run(NavigationAction.COPY_TRANSCRIPT);
        Assert.assertEquals("new output", clipboard.getPrimaryClip().getItemAt(0).getText().toString());

        showSession(other);
        mController.run(NavigationAction.COPY_TRANSCRIPT);
        Assert.assertEquals("other session", clipboard.getPrimaryClip().getItemAt(0).getText().toString());
    }

    @Test
    public void testClearInFullScreenProgram() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        TerminalFixtures.append(session, "old shell output\033[?1049h\033[Hvim");
        showSession(session);

        mController.run(NavigationAction.CLEAR);
        Assert.assertTrue(session.getEmulator().isAlternateBufferActive());
        Assert.assertEquals("", session.getEmulator().getScreen().getTranscriptText());
        TerminalFixtures.append(session, "\033[?1049l");
        Assert.assertEquals("", session.getEmulator().getScreen().getTranscriptText());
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
