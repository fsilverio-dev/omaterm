package com.termux.app;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.text.Selection;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.webkit.WebView;
import android.widget.CheckedTextView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;

import androidx.appcompat.widget.AppCompatCheckedTextView;
import androidx.appcompat.widget.ListPopupWindow;
import androidx.appcompat.widget.PopupMenu;

import com.termux.R;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.chatgpt.AssistantLauncher;
import com.termux.app.chatgpt.AssistantProvider;
import com.termux.app.chatgpt.AssistantSettings;
import com.termux.app.chatgpt.EmbeddedAssistant;
import com.termux.app.terminal.NavigationAction;
import com.termux.app.terminal.NavigationSettings;
import com.termux.app.terminal.ShortcutBarController;
import com.termux.app.terminal.TerminalFixtures;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.terminal.TermuxTerminalSessionClientBase;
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
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.RealObject;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.shadows.ShadowWebView;
import org.robolectric.util.ReflectionHelpers;

import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Checks that the navigation actions reach their handlers. The activity is not created, since that would need the
 * service and bootstrap, so only some of the actions that use its clients can be checked here.
 */
@RunWith(RobolectricTestRunner.class)
public class NavigationDispatchTest {

    private TermuxActivity mActivity;
    private ActivityController<TermuxActivity> mActivityController;
    private ShortcutBarController mController;

    @Before
    public void setUp() {
        mActivityController = Robolectric.buildActivity(TermuxActivity.class);
        mActivity = mActivityController.get();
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

    @Implements(WebView.class)
    public static class EditorShadow extends ShadowWebView {
        @RealObject private WebView view;
        boolean editable = true;
        int pasteAction;
        final List<KeyEvent> keys = new ArrayList<>();

        @Implementation
        protected boolean onCheckIsTextEditor() {
            return editable;
        }

        @Implementation
        protected InputConnection onCreateInputConnection(EditorInfo info) {
            return new BaseInputConnection(view, true) {
                @Override
                public boolean performContextMenuAction(int id) {
                    pasteAction = id;
                    return true;
                }
            };
        }

        @Implementation
        protected boolean dispatchKeyEvent(KeyEvent event) {
            keys.add(event);
            return true;
        }
    }

    private EmbeddedAssistant showAssistant() {
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        ReflectionHelpers.setField(mActivity, "mPreferences", TermuxAppSharedPreferences.build(mActivity));
        LinearLayout workspace = new LinearLayout(mActivity);
        workspace.setOrientation(LinearLayout.VERTICAL);
        FrameLayout browser = new FrameLayout(mActivity);
        browser.setVisibility(View.GONE);
        workspace.addView(browser, new LinearLayout.LayoutParams(-1, 0, 1));
        LayoutInflater.from(mActivity).inflate(R.layout.view_shortcut_bar, workspace, true);
        mActivity.setContentView(workspace);
        mActivityController.visible();
        ReflectionHelpers.setField(mActivity, "mIsVisible", true);
        mActivityController.windowFocusChanged(true);
        mController.onCreate();
        ReflectionHelpers.setField(mActivity, "mShortcutBarController", mController);
        EmbeddedAssistant assistant = new EmbeddedAssistant(mActivity, browser);
        ReflectionHelpers.setField(mActivity, "mEmbeddedAssistant", assistant);
        mActivity.getSharedPreferences(AssistantSettings.STORE, Context.MODE_PRIVATE)
            .edit().putBoolean("embedded", false).putBoolean("partial_tab", true)
            .putString(AssistantSettings.DEFAULT, AssistantProvider.CHATGPT.name()).apply();
        AssistantLauncher.openPreferred(mActivity);
        return assistant;
    }

    @Test
    public void testMoreKeepsAssistantAndDisablesTerminalActions() {
        EmbeddedAssistant assistant = showAssistant();
        View more = mActivity.findViewById(R.id.shortcut_more);
        more.performClick();
        Assert.assertTrue(assistant.isShown());

        Menu menu = new PopupMenu(mActivity, more).getMenu();
        for (NavigationAction action : NavigationAction.values()) menu.add(0, action.ordinal(), 0, action.getTitle());
        mController.updateMenuState(menu);
        for (NavigationAction action : Arrays.asList(NavigationAction.CLEAR, NavigationAction.COPY_TRANSCRIPT,
            NavigationAction.RENAME_SESSION, NavigationAction.RESET_TERMINAL, NavigationAction.SHARE_TRANSCRIPT,
            NavigationAction.REPORT_ISSUE, NavigationAction.TAB)) {
            Assert.assertFalse(action.name(), menu.findItem(action.ordinal()).isEnabled());
            mController.run(action); // Exercise the dispatch guard independently of the menu.
            Assert.assertTrue(assistant.isShown());
        }
        for (NavigationAction action : Arrays.asList(NavigationAction.PASTE, NavigationAction.ENTER,
            NavigationAction.KEYBOARD, NavigationAction.SETTINGS, NavigationAction.HELP, NavigationAction.SHELL,
            NavigationAction.SESSIONS, NavigationAction.WATTS, NavigationAction.SSH))
            Assert.assertTrue(action.name(), menu.findItem(action.ordinal()).isEnabled());
        assertStarts(NavigationAction.SETTINGS, SettingsActivity.class);
        Assert.assertTrue(assistant.isShown());
    }

    @Test
    @Config(shadows = EditorShadow.class)
    public void testMoreKeepsOnePopupForPasteAndEnterAndBackOnlyClosesMenu() throws Exception {
        TerminalSession terminal = TerminalFixtures.createSession(20, 3, 100);
        showSession(terminal);
        EmbeddedAssistant assistant = showAssistant();
        WebView editor = assistant.getInputView();
        EditorShadow input = Shadow.extract(editor);
        setEditorFocus(editor, true);

        mActivity.findViewById(R.id.shortcut_more).performClick();
        ListPopupWindow popup = ReflectionHelpers.getField(mController, "mMorePopup");
        Assert.assertFalse(popup.isModal());
        // The Robolectric popup simulates a separate window. Keep the host focus as Android does for this popup.
        mActivityController.windowFocusChanged(true);
        setEditorFocus(editor, true);
        clickMore(popup, NavigationAction.PASTE);
        clickMore(popup, NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        Assert.assertTrue(popup.isShowing());
        Assert.assertEquals(android.R.id.paste, input.pasteAction);
        assertEditorEnter(input);
        Assert.assertSame(terminal, mActivity.getCurrentSession());

        mActivity.onBackPressed();
        Assert.assertFalse(popup.isShowing());
        Assert.assertTrue(assistant.isShown());

        mActivity.findViewById(R.id.shortcut_more).performClick();
        popup = ReflectionHelpers.getField(mController, "mMorePopup");
        clickMore(popup, NavigationAction.SETTINGS);
        Assert.assertFalse(popup.isShowing());
        Assert.assertEquals(SettingsActivity.class.getName(),
            Shadows.shadowOf(mActivity).getNextStartedActivity().getComponent().getClassName());
    }

    @Test
    public void testCopyTranscriptKeepsTerminalMoreOpen() throws Exception {
        TerminalSession terminal = TerminalFixtures.createSession(20, 3, 100);
        showSession(terminal);
        TerminalFixtures.append(terminal, "visible output");
        showAssistant().hide();
        mActivity.findViewById(R.id.shortcut_more).performClick();
        ListPopupWindow popup = ReflectionHelpers.getField(mController, "mMorePopup");
        clickMore(popup, NavigationAction.COPY_TRANSCRIPT);
        Assert.assertTrue(popup.isShowing());
        assertToast(R.string.msg_transcript_copied);
        Assert.assertSame(terminal, mActivity.getCurrentSession());
    }

    @Test
    public void testTabWritesOnlyToTheActiveTerminalAndKeepsMoreOpen() throws Exception {
        TerminalSession terminal = TerminalFixtures.createSession(20, 3, 100);
        showSession(terminal);
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        ReflectionHelpers.setField(terminal, "mShellPid", 12345);
        Object input = ReflectionHelpers.getField(terminal, "mTerminalToProcessIOQueue");
        EmbeddedAssistant assistant = showAssistant();
        assistant.hide();

        View more = mActivity.findViewById(R.id.shortcut_more);
        more.performClick();
        ListPopupWindow popup = ReflectionHelpers.getField(mController, "mMorePopup");
        clickMore(popup, NavigationAction.TAB);
        Assert.assertEquals("\t", readTerminalInput(input));
        Assert.assertTrue(popup.isShowing());
        Assert.assertTrue(mController.dismissMoreMenu());

        AssistantLauncher.openPreferred(mActivity);
        more.performClick();
        ListPopupWindow assistantPopup = ReflectionHelpers.getField(mController, "mMorePopup");
        for (int i = 0; i < assistantPopup.getListView().getCount(); i++) {
            MenuItem item = (MenuItem) assistantPopup.getListView().getItemAtPosition(i);
            if (item.getItemId() == NavigationAction.TAB.ordinal()) {
                Assert.assertFalse(item.isEnabled());
                Assert.assertFalse(assistantPopup.getListView().getAdapter().isEnabled(i));
                mController.run(NavigationAction.TAB);
                Assert.assertEquals("", readTerminalInput(input));
                Assert.assertTrue(assistantPopup.isShowing());
                return;
            }
        }
        Assert.fail("Missing Tab action in Assistant More menu");
    }

    @Test
    public void testMoreRendersAndRebindsAppCompatRowsInBothWorkspaces() throws Exception {
        TerminalSession terminal = TerminalFixtures.createSession(20, 3, 100);
        showSession(terminal);
        ReflectionHelpers.setField(terminal, "mShellPid", 12345);
        // The fixture skips Activity.onCreate, so install its normal AppCompat inflater explicitly.
        mActivity.getDelegate().installViewFactory();
        Assert.assertTrue(new NavigationSettings(mActivity).setVisible(
            NavigationSettings.Menu.MORE, NavigationAction.KEEP_SCREEN_ON, true));
        EmbeddedAssistant assistant = showAssistant();
        assistant.hide();
        mActivity.getPreferences().setKeepScreenOn(true);
        mActivity.getTerminalView().setKeepScreenOn(true);

        View more = mActivity.findViewById(R.id.shortcut_more);
        more.performClick();
        ListPopupWindow terminalPopup = ReflectionHelpers.getField(mController, "mMorePopup");
        Assert.assertTrue(terminalPopup.isShowing());
        ListView terminalRows = terminalPopup.getListView();
        CheckedTextView row = bindMoreRow(terminalRows, NavigationAction.KEEP_SCREEN_ON, null);
        Assert.assertTrue(row.isChecked());
        Assert.assertNotNull(row.getCheckMarkDrawable());

        Assert.assertSame(row, bindMoreRow(terminalRows, NavigationAction.TAB, row));
        Assert.assertNull(row.getCheckMarkDrawable());
        Assert.assertFalse(row.isChecked());
        Assert.assertTrue(row.isEnabled());

        clickMore(terminalPopup, NavigationAction.KEEP_SCREEN_ON);
        Assert.assertTrue(terminalPopup.isShowing());
        Assert.assertSame(row, bindMoreRow(terminalRows, NavigationAction.KEEP_SCREEN_ON, row));
        Assert.assertFalse(row.isChecked());
        Assert.assertNotNull(row.getCheckMarkDrawable());
        Assert.assertTrue(mController.dismissMoreMenu());

        AssistantLauncher.openPreferred(mActivity);
        more.performClick();
        ListPopupWindow assistantPopup = ReflectionHelpers.getField(mController, "mMorePopup");
        Assert.assertTrue(assistantPopup.isShowing());
        ListView assistantRows = assistantPopup.getListView();
        CheckedTextView assistantRow = bindMoreRow(assistantRows, NavigationAction.TAB, null);
        Assert.assertFalse(assistantRow.isEnabled());
        Assert.assertNull(assistantRow.getCheckMarkDrawable());
        Assert.assertSame(assistantRow, bindMoreRow(assistantRows, NavigationAction.PASTE, assistantRow));
        Assert.assertTrue(assistantRow.isEnabled());
        Assert.assertNull(assistantRow.getCheckMarkDrawable());
    }

    private static CheckedTextView bindMoreRow(ListView list, NavigationAction action, View recycled) {
        for (int i = 0; i < list.getCount(); i++) {
            MenuItem item = (MenuItem) list.getItemAtPosition(i);
            if (item.getItemId() != action.ordinal()) continue;
            View view = list.getAdapter().getView(i, recycled, list);
            Assert.assertTrue(view instanceof AppCompatCheckedTextView);
            CheckedTextView row = (CheckedTextView) view;
            Assert.assertEquals(item.getTitle(), row.getText());
            Assert.assertNotNull(item.getIcon());
            Assert.assertSame(item.getIcon(), row.getCompoundDrawablesRelative()[0]);
            return row;
        }
        throw new AssertionError("Missing More action " + action);
    }

    @Test
    public void testMoreTapsToggleEvenWhenAnOutsideEventCouldArriveFirst() {
        EmbeddedAssistant assistant = showAssistant();
        View more = mActivity.findViewById(R.id.shortcut_more);
        View decor = mActivity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 480, 800);
        tapActivity(more);
        ListPopupWindow first = ReflectionHelpers.getField(mController, "mMorePopup");
        Assert.assertNotNull(first);
        Assert.assertTrue(first.isShowing());

        // Robolectric does not route a touch to two windows. Deliver the popup's notification
        // first when it watches outside touches, as Android can do before the anchor receives up.
        PopupWindow window = ReflectionHelpers.getField(first, "mPopup");
        if (window.isOutsideTouchable()) window.dismiss();
        tapActivity(more);
        Assert.assertFalse(first.isShowing());
        Assert.assertNull(ReflectionHelpers.getField(mController, "mMorePopup"));

        tapActivity(more);
        ListPopupWindow next = ReflectionHelpers.getField(mController, "mMorePopup");
        Assert.assertNotNull(next);
        Assert.assertTrue(next.isShowing());
        tapActivity(10, 200);
        Assert.assertFalse(next.isShowing());
        Assert.assertNull(ReflectionHelpers.getField(mController, "mMorePopup"));
        Assert.assertTrue(assistant.isShown());
    }

    private void tapActivity(View target) {
        int[] position = new int[2];
        target.getLocationInWindow(position);
        tapActivity(position[0] + target.getWidth() / 2f, position[1] + target.getHeight() / 2f);
    }

    private void tapActivity(float x, float y) {
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
            mActivity.dispatchTouchEvent(event);
            event.recycle();
        }
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void testMoreDismissesWhenWorkspaceChanges() {
        EmbeddedAssistant assistant = showAssistant();
        View more = mActivity.findViewById(R.id.shortcut_more);
        more.performClick();
        ListPopupWindow popup = ReflectionHelpers.getField(mController, "mMorePopup");
        Assert.assertTrue(popup.isShowing());
        assistant.hide();
        more.getViewTreeObserver().dispatchOnGlobalLayout();
        Assert.assertFalse(popup.isShowing());
        Assert.assertNull(ReflectionHelpers.getField(mController, "mMorePopup"));
    }

    private static void clickMore(ListPopupWindow popup, NavigationAction action) {
        for (int position = 0; position < popup.getListView().getCount(); position++) {
            MenuItem item = (MenuItem) popup.getListView().getItemAtPosition(position);
            if (item.getItemId() == action.ordinal()) {
                Assert.assertTrue(item.isEnabled());
                Assert.assertTrue(popup.performItemClick(position));
                return;
            }
        }
        Assert.fail("Missing More action " + action);
    }

    @Test
    @Config(shadows = EditorShadow.class)
    public void testAssistantInputStaysInFocusedMainOrPopupEditor() throws Exception {
        TerminalSession terminal = TerminalFixtures.createSession(20, 3, 100);
        showSession(terminal);
        ReflectionHelpers.setField(terminal, "mShellPid", 12345);
        EmbeddedAssistant assistant = showAssistant();
        WebView parent = assistant.getInputView();
        Assert.assertNotNull(parent);
        EditorShadow main = Shadow.extract(parent);
        ShadowLooper.idleMainLooper();
        setEditorFocus(parent, true);
        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(android.R.id.paste, main.pasteAction);
        assertEditorEnter(main);

        Message request = Message.obtain(new Handler(Looper.getMainLooper()), 0, parent.new WebViewTransport());
        Assert.assertTrue(Shadows.shadowOf(parent).getWebChromeClient().onCreateWindow(parent, false, true, request));
        Assert.assertNull(assistant.getInputView());
        WebView popup = ((WebView.WebViewTransport) request.obj).getWebView();
        Shadows.shadowOf(popup).getWebViewClient().onPageStarted(popup, "https://auth.openai.com/log-in", null);
        Assert.assertSame(popup, assistant.getInputView());
        EditorShadow child = Shadow.extract(popup);
        setEditorFocus(popup, true);
        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(android.R.id.paste, child.pasteAction);
        assertEditorEnter(child);

        child.editable = false;
        child.pasteAction = 0;
        child.keys.clear();
        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(0, child.pasteAction);
        Assert.assertTrue(child.keys.isEmpty());

        child.editable = true;
        setEditorFocus(popup, false);
        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(0, child.pasteAction);
        Assert.assertTrue(child.keys.isEmpty());
        Assert.assertEquals(2, main.keys.size());
        Assert.assertEquals("", readTerminalInput(ReflectionHelpers.getField(terminal, "mTerminalToProcessIOQueue")));
        Assert.assertTrue(assistant.isShown());
    }

    @Test
    @Config(shadows = EditorShadow.class)
    public void testDeferredAssistantInputExpiresEvenWhenReturningToSameEditor() throws Exception {
        showSession(TerminalFixtures.createSession(20, 3, 100));
        EmbeddedAssistant assistant = showAssistant();
        WebView editor = assistant.getInputView();
        EditorShadow input = Shadow.extract(editor);
        setEditorFocus(editor, true);
        mActivityController.windowFocusChanged(false);
        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);

        assistant.hide();
        AssistantLauncher.openPreferred(mActivity);
        Assert.assertSame(editor, assistant.getInputView());
        setEditorFocus(editor, true);
        mActivityController.windowFocusChanged(true);
        ShadowLooper.idleMainLooper();

        Assert.assertEquals(0, input.pasteAction);
        Assert.assertTrue(input.keys.isEmpty());
        mController.run(NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        assertEditorEnter(input);
    }

    private static void setEditorFocus(WebView view, boolean focused) {
        // ShadowWebView supplies a fake renderer. Model its Android focus without a live editor.
        int focusedFlag = ReflectionHelpers.getStaticField(View.class, "PFLAG_FOCUSED");
        int flags = ReflectionHelpers.getField(view, "mPrivateFlags");
        ReflectionHelpers.setField(view, "mPrivateFlags", focused ? flags | focusedFlag : flags & ~focusedFlag);
        Assert.assertEquals(focused, view.hasFocus());
    }

    private static void assertEditorEnter(EditorShadow editor) {
        Assert.assertEquals(2, editor.keys.size());
        Assert.assertEquals(KeyEvent.KEYCODE_ENTER, editor.keys.get(0).getKeyCode());
        Assert.assertEquals(KeyEvent.ACTION_DOWN, editor.keys.get(0).getAction());
        Assert.assertEquals(KeyEvent.KEYCODE_ENTER, editor.keys.get(1).getKeyCode());
        Assert.assertEquals(KeyEvent.ACTION_UP, editor.keys.get(1).getAction());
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

    private void showTerminalWindow() {
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        LinearLayout host = new LinearLayout(mActivity);
        host.addView(mActivity.mTerminalView, new LinearLayout.LayoutParams(0, 0));
        mActivity.setContentView(host);
        mActivityController.visible();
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

    @Test(timeout = 10000)
    public void testUndrainedQueueKeepsUiResponsiveAndPreservesPasteTabEnter() throws Exception {
        TerminalSession first = TerminalFixtures.createSession(20, 3, 100);
        showSession(first);
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        ReflectionHelpers.setField(first, "mShellPid", 12345);
        TerminalFixtures.append(first, "\033[?2004h");
        String line = "echo café 😺";
        String paste = String.join("\r\n", Collections.nCopies(800, line));
        ClipboardManager clipboard = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("multiline", paste));

        // No PTY consumer is running. A main-looper callback behind these actions must still execute.
        Handler main = new Handler(Looper.getMainLooper());
        main.post(() -> mController.run(NavigationAction.PASTE));
        main.post(() -> mController.run(NavigationAction.TAB));
        main.post(() -> mController.run(NavigationAction.ENTER));
        AtomicBoolean responsive = new AtomicBoolean();
        main.post(() -> responsive.set(true));
        ShadowLooper.idleMainLooper();
        Assert.assertTrue(responsive.get());

        TerminalSession second = TerminalFixtures.createSession(20, 3, 100);
        ReflectionHelpers.setField(second, "mShellPid", 12346);
        mActivity.mTerminalView.attachSession(second);
        Object firstQueue = ReflectionHelpers.getField(first, "mTerminalToProcessIOQueue");
        Object secondQueue = ReflectionHelpers.getField(second, "mTerminalToProcessIOQueue");
        Assert.assertEquals("", readTerminalInput(secondQueue));
        Assert.assertEquals("\033[200~" + paste.replace("\r\n", "\r") + "\033[201~\t\r",
            readTerminalInput(firstQueue, 32768));
    }

    @Test
    public void testOverCapacityRejectsEntirePasteAndPreservesAcceptedBytes() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        showSession(session);
        showTerminalWindow();
        ReflectionHelpers.setField(mActivity, "mIsVisible", true);
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        session.updateTerminalSessionClient(new TermuxTerminalSessionActivityClient(mActivity));
        TerminalFixtures.append(session, "\033[?2004h");
        int capacity = ReflectionHelpers.getStaticField(TerminalSession.class, "USER_INPUT_CAPACITY_BYTES");
        byte[] accepted = new byte[capacity - 6];
        Arrays.fill(accepted, (byte) 'a');
        session.write(accepted, 0, accepted.length);
        session.getEmulator().paste("😺");
        assertToast(R.string.msg_terminal_input_rejected);
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        Assert.assertEquals(new String(accepted, StandardCharsets.UTF_8), readTerminalInput(queue, capacity));
        Assert.assertTrue(session.tryWriteInput("ready"));
        Assert.assertEquals("ready", readTerminalInput(queue));
        ShadowToast.reset();
        String mixed = "é\033😺\u0085\r\u009b\n";
        // Normalized UTF-8 fits by itself, but the framing and Enter exceed the limit.
        String oversized = String.join("", Collections.nCopies((capacity - 13) / 7 + 1, mixed));
        session.getEmulator().paste(oversized, true);
        assertToast(R.string.msg_terminal_input_rejected);
        Assert.assertEquals("", readTerminalInput(queue));

        session.getEmulator().paste(mixed, true);
        Assert.assertEquals("\033[200~é😺\r\033[201~\r", readTerminalInput(queue));
    }

    @Test
    public void testSessionExitCancelsPendingPtyInput() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        session.write("pending");
        ReflectionHelpers.callInstanceMethod(session, "cleanupResources",
            ReflectionHelpers.ClassParameter.from(int.class, 0));
        Assert.assertFalse(session.isRunning());
        Assert.assertFalse(session.tryWriteInput("after close"));
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        int length = ReflectionHelpers.callInstanceMethod(queue, "read",
            ReflectionHelpers.ClassParameter.from(byte[].class, new byte[8]),
            ReflectionHelpers.ClassParameter.from(boolean.class, false));
        Assert.assertEquals(-1, length);
    }

    @Test
    public void testOldImeConnectionCannotWriteAfterSessionSwitchAndReturn() throws Exception {
        TerminalSession first = TerminalFixtures.createSession(20, 3, 100);
        TerminalSession second = TerminalFixtures.createSession(20, 3, 100);
        showSession(first);
        showTerminalWindow();
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        ReflectionHelpers.setField(first, "mShellPid", 12345);
        ReflectionHelpers.setField(second, "mShellPid", 12346);
        InputConnection original = mActivity.mTerminalView.onCreateInputConnection(new EditorInfo());
        Assert.assertTrue(original.commitText("é", 1));

        mActivity.mTerminalView.attachSession(second);
        mActivity.mTerminalView.mEmulator = second.getEmulator();
        Assert.assertFalse(original.commitText("stale", 1));
        Assert.assertFalse(original.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)));
        Assert.assertEquals("", readTerminalInput(ReflectionHelpers.getField(second, "mTerminalToProcessIOQueue")));

        mActivity.mTerminalView.attachSession(first);
        mActivity.mTerminalView.mEmulator = first.getEmulator();
        Assert.assertFalse(original.finishComposingText());
        InputConnection replacement = mActivity.mTerminalView.onCreateInputConnection(new EditorInfo());
        Assert.assertTrue(replacement.commitText("😺", 1));
        Assert.assertEquals("é😺", readTerminalInput(ReflectionHelpers.getField(first, "mTerminalToProcessIOQueue")));
    }

    private static String readTerminalInput(Object input) {
        return readTerminalInput(input, 64);
    }

    private static String readTerminalInput(Object input, int capacity) {
        byte[] bytes = new byte[capacity];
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


    @Test
    public void testImeDeletionRejectsWholeOperationAndRetriesWithComposition() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        showSession(null);
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        mActivity.setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        LinearLayout host = new LinearLayout(mActivity);
        mActivity.mTerminalView.setTextSize(24);
        host.addView(mActivity.mTerminalView, new LinearLayout.LayoutParams(-1, -1));
        mActivity.setContentView(host);
        mActivityController.visible().windowFocusChanged(true);
        View decor = mActivity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 480, 800);
        mActivity.mTerminalView.setFocusableInTouchMode(true);
        Assert.assertTrue(mActivity.mTerminalView.requestFocus());
        mActivity.mTerminalView.mTermSession = session;
        mActivity.mTerminalView.mEmulator = session.getEmulator();
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        int capacity = ReflectionHelpers.getStaticField(TerminalSession.class, "USER_INPUT_CAPACITY_BYTES");
        byte[] prefill = new byte[capacity - 1];
        Arrays.fill(prefill, (byte) 'x');
        session.write(prefill, 0, prefill.length);
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");

        BaseInputConnection ime = (BaseInputConnection) mActivity.mTerminalView.onCreateInputConnection(new EditorInfo());
        ime.getEditable().append("ab");
        Selection.setSelection(ime.getEditable(), 2);
        Assert.assertTrue(ime.setComposingText("draft", 1));

        boolean accepted = ime.deleteSurroundingText(2, 0);
        String queued = readTerminalInput(queue, capacity);
        Assert.assertEquals(prefill.length, queued.length());
        Assert.assertEquals(new String(prefill, StandardCharsets.UTF_8), queued);
        Assert.assertFalse(accepted);
        Assert.assertEquals("abdraft", ime.getEditable().toString());
        Assert.assertEquals(7, Selection.getSelectionStart(ime.getEditable()));
        Assert.assertEquals(2, BaseInputConnection.getComposingSpanStart(ime.getEditable()));

        Assert.assertTrue(ime.deleteSurroundingText(2, 0));
        Assert.assertEquals("\u007f\u007f", readTerminalInput(queue));
        Assert.assertEquals("draft", ime.getEditable().toString());
        Assert.assertTrue(ime.finishComposingText());
        Assert.assertEquals("draft", readTerminalInput(queue));
        Assert.assertTrue(ime.deleteSurroundingText(1, 0));
        Assert.assertEquals("\u007f", readTerminalInput(queue));

        Assert.assertFalse(ime.deleteSurroundingText(Integer.MAX_VALUE, 0));
        ime.getEditable().append("a😺");
        Selection.setSelection(ime.getEditable(), ime.getEditable().length());
        Assert.assertTrue(ime.deleteSurroundingTextInCodePoints(1, 0));
        Assert.assertEquals("a", ime.getEditable().toString());
        Assert.assertEquals("", readTerminalInput(queue));
    }

    @Test
    public void testImeCommitRejectsWholeOperationAndRetriesWithComposition() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        showSession(session);
        showTerminalWindow();
        ReflectionHelpers.setField(mActivity, "mProperties", TermuxAppSharedProperties.init(mActivity));
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        int capacity = ReflectionHelpers.getStaticField(TerminalSession.class, "USER_INPUT_CAPACITY_BYTES");
        byte[] prefill = new byte[capacity - 6];
        Arrays.fill(prefill, (byte) 'x');
        session.write(prefill, 0, prefill.length);
        InputConnection ime = mActivity.mTerminalView.onCreateInputConnection(new EditorInfo());
        Assert.assertTrue(ime.setComposingText("draft", 1));
        Assert.assertFalse(ime.commitText("echo 😺\n", 1));
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        Assert.assertEquals(new String(prefill, StandardCharsets.UTF_8), readTerminalInput(queue, capacity));
        Assert.assertEquals("draft", ((BaseInputConnection) ime).getEditable().toString());
        Assert.assertTrue(ime.commitText("echo 😺\n", 1));
        Assert.assertEquals("echo 😺\r", readTerminalInput(queue));
    }

    @Test
    public void testCursorPositionReplyFollowsSaturatedUserInput() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        int capacity = ReflectionHelpers.getStaticField(TerminalSession.class, "USER_INPUT_CAPACITY_BYTES");
        byte[] prefill = new byte[capacity];
        Arrays.fill(prefill, (byte) 'x');
        session.write(prefill, 0, prefill.length);
        TerminalFixtures.append(session, "\033[6n");
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        Assert.assertEquals(new String(prefill, StandardCharsets.UTF_8) + "\033[1;1R",
            readTerminalInput(queue, capacity + 64));
        Assert.assertEquals("", readTerminalInput(queue));
    }

    @Test
    public void testExhaustedProtocolReserveReportsRejectionWithoutTruncatingReplies() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        int capacity = ReflectionHelpers.getStaticField(TerminalSession.class, "INPUT_CAPACITY_BYTES");
        int userLimit = ReflectionHelpers.getStaticField(TerminalSession.class, "USER_INPUT_CAPACITY_BYTES");
        int[] rejections = {0};
        session.updateTerminalSessionClient(new TermuxTerminalSessionClientBase() {
            @Override
            public void onProtocolResponseRejected(TerminalSession target) {
                Assert.assertSame(session, target);
                rejections[0]++;
            }
        });
        byte[] input = new byte[userLimit];
        Arrays.fill(input, (byte) 'x');
        session.write(input, 0, input.length);
        String reply = "\033[1;1R";
        int repliesThatFit = (capacity - userLimit) / reply.length();
        for (int i = 0; i < repliesThatFit + 2; i++) TerminalFixtures.append(session, "\033[6n");
        Assert.assertEquals(1, rejections[0]);
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        Assert.assertEquals(new String(input, StandardCharsets.UTF_8) +
            String.join("", Collections.nCopies(repliesThatFit, reply)), readTerminalInput(queue, capacity));
        TerminalFixtures.append(session, "\033[6n");
        Assert.assertEquals(reply, readTerminalInput(queue));
    }

    @Test
    public void testConcurrentCodePointWritesPreserveUtf8AndAltPrefixes() throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 3, 100);
        ReflectionHelpers.setField(session, "mShellPid", 12345);
        Object queue = ReflectionHelpers.getField(session, "mTerminalToProcessIOQueue");
        CountDownLatch start = new CountDownLatch(1);
        Thread left = new Thread(() -> {
            try { start.await(); } catch (InterruptedException e) { throw new AssertionError(e); }
            for (int i = 0; i < 20000; i++) session.writeCodePoint(true, 'é');
        });
        Thread right = new Thread(() -> {
            try { start.await(); } catch (InterruptedException e) { throw new AssertionError(e); }
            for (int i = 0; i < 20000; i++) session.writeCodePoint(false, 0x1f63a);
        });
        left.start();
        right.start();
        start.countDown();
        left.join();
        right.join();
        byte[] data = new byte[262144];
        int n = ReflectionHelpers.callInstanceMethod(queue, "read",
            ReflectionHelpers.ClassParameter.from(byte[].class, data),
            ReflectionHelpers.ClassParameter.from(boolean.class, false));
        Assert.assertEquals(140000, n);
        String result = new String(data, 0, n, StandardCharsets.UTF_8);
        int escaped = 0;
        int emoji = 0;
        for (int i = 0; i < result.length(); i += 2) {
            if (result.startsWith("\033é", i)) escaped++;
            else if (result.startsWith("😺", i)) emoji++;
            else Assert.fail("Invalid UTF-8 or an unexpected input sequence at index " + i);
        }
        Assert.assertEquals(20000, escaped);
        Assert.assertEquals(20000, emoji);
    }

    @Test
    @Config(shadows = EditorShadow.class)
    public void testPendingAssistantInputExpiresOnSameViewHistoryChange() throws Exception {
        showSession(TerminalFixtures.createSession(20, 3, 100));
        EmbeddedAssistant assistant = showAssistant();
        WebView editor = assistant.getInputView();
        EditorShadow input = Shadow.extract(editor);
        android.webkit.WebViewClient client = Shadows.shadowOf(editor).getWebViewClient();
        String oldPage = "https://chatgpt.com/c/old";
        editor.loadUrl(oldPage);
        ShadowLooper.idleMainLooper();
        client.onPageStarted(editor, oldPage, null);
        client.onPageFinished(editor, oldPage);
        setEditorFocus(editor, true);
        Assert.assertTrue(mActivity.getWindow().getDecorView().hasWindowFocus());
        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        String newPage = "https://chatgpt.com/c/new";
        client.doUpdateVisitedHistory(editor, newPage, false);
        Assert.assertSame(editor, assistant.getInputView());
        Assert.assertTrue(editor.hasFocus());
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(0, input.pasteAction);
        Assert.assertTrue(input.keys.isEmpty());

        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        client.doUpdateVisitedHistory(editor, newPage + "#composer", false);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(0, input.pasteAction);
        Assert.assertTrue(input.keys.isEmpty());

        mController.run(NavigationAction.PASTE);
        mController.run(NavigationAction.ENTER);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(android.R.id.paste, input.pasteAction);
        assertEditorEnter(input);
    }
}
