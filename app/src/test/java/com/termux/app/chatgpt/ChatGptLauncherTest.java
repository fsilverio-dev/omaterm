package com.termux.app.chatgpt;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabsService;
import androidx.fragment.app.DialogFragment;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.chatgpt.ChatGptProject.LocationType;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Tests the picker, the intents, and what happens without a suitable browser and for repeated taps. */
@RunWith(RobolectricTestRunner.class)
public class ChatGptLauncherTest {

    private static final String BROWSER = "org.example.browser";
    private static final String HOME_URL = "https://chatgpt.com/";
    private static final String PROJECT_URL = "https://chatgpt.com/g/g-p-0123abcd/project";
    private static final String URL = "https://chatgpt.com/c/00000000-0000-4000-8000-000000000001";

    /** Records the started activities, or fails like Android does if none is found. */
    public static class TestActivity extends AppCompatActivity {
        final List<Intent> mStarted = new ArrayList<>();
        boolean mFails;
        int mRequestCode = -1;

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
            super.onCreate(savedInstanceState);
        }

        @Override
        public void startActivity(Intent intent) {
            if (mFails) throw new ActivityNotFoundException();
            mStarted.add(intent);
        }

        @Override
        public void startActivityForResult(Intent intent, int requestCode) {
            startActivity(intent);
            mRequestCode = requestCode;
        }
    }

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final ChatGptBookmarks mBookmarks = new ChatGptBookmarks(mContext);
    private ActivityController<TestActivity> mController;
    private TestActivity mActivity;
    private String mProjectId;
    private String mConversationId;

    @Before
    public void setUp() {
        ChatGptLauncher.resetForTests();
        mController = Robolectric.buildActivity(TestActivity.class).setup();
        mActivity = mController.get();

        Assert.assertTrue(mBookmarks.saveProject(null, "Demo", LocationType.REMOTE, "host:demo", PROJECT_URL));
        mProjectId = mBookmarks.getProjects().get(0).id;
        Assert.assertTrue(mBookmarks.saveConversation(mProjectId, null, "Plan", URL));
        mConversationId = mBookmarks.getProjects().get(0).conversations.get(0).id;
    }

    @After
    public void tearDown() {
        ChatGptLauncher.resetForTests();
    }

    private void installBrowser(String packageName, boolean supportsCustomTabs) throws Exception {
        ShadowPackageManager packageManager = Shadows.shadowOf(mContext.getPackageManager());
        ComponentName activity = new ComponentName(packageName, packageName + ".MainActivity");
        packageManager.addActivityIfNotPresent(activity).exported = true;
        IntentFilter filter = new IntentFilter(Intent.ACTION_VIEW);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        filter.addCategory(Intent.CATEGORY_BROWSABLE);
        filter.addDataScheme("http");
        filter.addDataScheme("https");
        packageManager.addIntentFilterForActivity(activity, filter);

        if (!supportsCustomTabs) return;
        ComponentName service = new ComponentName(packageName, packageName + ".CustomTabsService");
        packageManager.addServiceIfNotPresent(service).exported = true;
        packageManager.addIntentFilterForService(service,
            new IntentFilter(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION));
    }

    private <T extends DialogFragment> T findDialog(String tag) {
        ShadowLooper.idleMainLooper();
        @SuppressWarnings("unchecked")
        T dialog = (T) mActivity.getSupportFragmentManager().findFragmentByTag(tag);
        return dialog;
    }

    private AlertDialog getDialog(String tag) {
        DialogFragment fragment = findDialog(tag);
        Assert.assertNotNull(tag, fragment);
        return (AlertDialog) fragment.requireDialog();
    }

    private static void click(AlertDialog dialog, int button) {
        dialog.getButton(button).performClick();
        ShadowLooper.idleMainLooper();
    }

    private void open() {
        ChatGptLauncher.open(mActivity, mProjectId, mConversationId);
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void testCustomTabIntent() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ThemeManager.selectTheme(mContext, theme);
            Intent intent = ChatGptLauncher.createCustomTabIntent(mContext, URL, BROWSER);
            Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX));
            Assert.assertEquals(Intent.ACTION_VIEW, intent.getAction());
            Assert.assertEquals(URL, intent.getDataString());
            Assert.assertEquals(BROWSER, intent.getPackage());
            Assert.assertTrue("Makes it a Custom Tab", intent.hasExtra(CustomTabsIntent.EXTRA_SESSION));
            Assert.assertEquals(theme.getId(), ThemeManager.getSelectedThemeColor(mContext, R.attr.omatermColorBackground),
                intent.getIntExtra(CustomTabsIntent.EXTRA_TOOLBAR_COLOR, 0));
            Assert.assertEquals("Stays in the task of the terminal", 0, intent.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK);
        }
    }

    @Test
    public void testBrowserIntent() {
        Intent intent = AssistantLauncher.createBrowserIntent(URL);
        Assert.assertEquals(Intent.ACTION_VIEW, intent.getAction());
        Assert.assertEquals(URL, intent.getDataString());
        Assert.assertNotNull("Must not open the ChatGPT app", intent.getSelector());
        Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION));
    }

    @Test
    public void testFindCustomTabsBrowser() throws Exception {
        Assert.assertFalse(ChatGptLauncher.hasBrowser(mContext));
        Assert.assertNull(ChatGptLauncher.findCustomTabsBrowser(mContext));

        installBrowser("org.example.simple", false);
        Assert.assertTrue(ChatGptLauncher.hasBrowser(mContext));
        Assert.assertNull(ChatGptLauncher.findCustomTabsBrowser(mContext));

        installBrowser(BROWSER, true);
        Assert.assertEquals(BROWSER, ChatGptLauncher.findCustomTabsBrowser(mContext));
    }

    @Test
    public void testPickerOpensAndRemembersConversation() throws Exception {
        installBrowser(BROWSER, true);
        ChatGptPickerDialogFragment.show(mActivity);
        // Without a selected project: the start page and header.
        ViewGroup list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        Assert.assertEquals(2, list.getChildCount());
        list.getChildAt(1).performClick();
        // Then also the project page and conversation.
        Assert.assertEquals(4, list.getChildCount());
        Assert.assertEquals("The stored location is not shown", View.GONE,
            list.findViewById(R.id.chatgpt_project_summary).getVisibility());
        View row = list.getChildAt(3);
        Assert.assertEquals("Plan", ((TextView) row.findViewById(R.id.chatgpt_link_title)).getText().toString());

        row.performClick();
        row.performClick();
        Assert.assertNull(findDialog(ChatGptPickerDialogFragment.TAG));
        Assert.assertEquals("Opened once", 1, mActivity.mStarted.size());
        Assert.assertEquals(URL, mActivity.mStarted.get(0).getDataString());
        Assert.assertNotNull(mBookmarks.getLastProject());

        // The last conversation follows the start page after returning.
        mController.pause().resume();
        ChatGptPickerDialogFragment.show(mActivity);
        list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        Assert.assertEquals(3, list.getChildCount());
        list.getChildAt(1).performClick();
        Assert.assertEquals(2, mActivity.mStarted.size());
        Assert.assertEquals(URL, mActivity.mStarted.get(1).getDataString());

        // The start page does not replace it.
        mController.pause().resume();
        ChatGptPickerDialogFragment.show(mActivity);
        list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        list.getChildAt(0).performClick();
        Assert.assertEquals(HOME_URL, mActivity.mStarted.get(2).getDataString());
        Assert.assertNotNull(mBookmarks.getLastProject());
    }

    @Test
    public void testFirstUseWithoutBookmarksChoosesThenRemembersHome() throws Exception {
        installBrowser(BROWSER, true);
        mBookmarks.reset();
        ChatGptLauncher.openLastOrChoose(mActivity);
        ViewGroup list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        Assert.assertTrue(mActivity.mStarted.isEmpty());
        list.getChildAt(0).performClick();
        Assert.assertEquals(HOME_URL, mActivity.mStarted.get(0).getDataString());

        mController.pause().resume();
        ChatGptLauncher.openLastOrChoose(mActivity);
        Assert.assertEquals(HOME_URL, mActivity.mStarted.get(1).getDataString());
        Assert.assertTrue(mBookmarks.getProjects().isEmpty());
    }

    @Test
    public void testExistingRememberedConversationIsUsedUntilRemoved() throws Exception {
        installBrowser(BROWSER, true);
        mBookmarks.rememberConversation(mProjectId, mConversationId);
        ChatGptLauncher.openLastOrChoose(mActivity);
        Assert.assertEquals(URL, mActivity.mStarted.get(0).getDataString());

        mController.pause().resume();
        mBookmarks.removeConversation(mProjectId, mConversationId);
        ChatGptLauncher.openLastOrChoose(mActivity);
        getDialog(ChatGptPickerDialogFragment.TAG);
        Assert.assertEquals(1, mActivity.mStarted.size());
        Assert.assertEquals(1, mBookmarks.getProjects().size());
    }

    @Test
    public void testAssistantUsesResultLaunchOnlyForRequestedPartialTab() throws Exception {
        installBrowser(BROWSER, true);
        AssistantLauncher.open(mActivity, AssistantProvider.CLAUDE);
        Assert.assertEquals("https://claude.ai/", mActivity.mStarted.get(0).getDataString());
        Assert.assertEquals(-1, mActivity.mRequestCode);
        mController.pause().resume();

        EmbeddedAssistant.setPartialTabEnabled(mActivity, true);
        AssistantLauncher.open(mActivity, AssistantProvider.GEMINI);
        Intent partial = mActivity.mStarted.get(1);
        Assert.assertEquals("https://gemini.google.com/", partial.getDataString());
        Assert.assertEquals(BROWSER, partial.getPackage());
        Assert.assertEquals(AssistantLauncher.REQUEST_PARTIAL_TAB, mActivity.mRequestCode);
        Assert.assertTrue(CustomTabsIntent.getInitialActivityHeightPx(partial) > 0);
        mController.pause().resume();
    }

    @Test
    public void testPartialTabIsOptInAndKeepsLegacyEmbeddedPreference() throws Exception {
        installBrowser(BROWSER, true);
        mContext.getSharedPreferences("omaterm_assistant_view", Context.MODE_PRIVATE)
            .edit().putBoolean("embedded", true).apply();
        Assert.assertTrue(EmbeddedAssistant.isEnabled(mContext));
        Assert.assertFalse(EmbeddedAssistant.isPartialTabEnabled(mContext));

        EmbeddedAssistant.setPartialTabEnabled(mContext, true);
        ChatGptLauncher.openLastOrChoose(mActivity);
        ViewGroup list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        list.getChildAt(1).performClick();
        list.getChildAt(3).performClick();
        Intent partial = mActivity.mStarted.get(0);
        Assert.assertEquals(URL, partial.getDataString());
        Assert.assertEquals(BROWSER, partial.getPackage());
        Assert.assertEquals(Math.round(mContext.getResources().getDisplayMetrics().heightPixels * 0.8f),
            CustomTabsIntent.getInitialActivityHeightPx(
                ChatGptLauncher.createCustomTabIntent(mContext, URL, BROWSER)));
        Assert.assertTrue(CustomTabsIntent.getInitialActivityHeightPx(partial) > 0);
        Assert.assertEquals(CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE,
            partial.getIntExtra(CustomTabsIntent.EXTRA_ACTIVITY_HEIGHT_RESIZE_BEHAVIOR, -1));
        Assert.assertTrue(EmbeddedAssistant.isEnabled(mContext));

        EmbeddedAssistant.setPartialTabEnabled(mContext, false);
        mController.pause().resume();
        ChatGptLauncher.openLastOrChoose(mActivity);
        Assert.assertEquals(URL, mActivity.mStarted.get(1).getDataString());
        Assert.assertFalse(mActivity.mStarted.get(1).hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX));
    }

    @Test
    public void testStartPageWithoutCustomTabs() throws Exception {
        installBrowser(BROWSER, false);
        ChatGptLauncher.open(mActivity, null, null);
        Assert.assertTrue(mActivity.mStarted.isEmpty());
        click(getDialog(ChatGptFallbackDialogFragment.TAG), DialogInterface.BUTTON_POSITIVE);
        Assert.assertEquals(HOME_URL, mActivity.mStarted.get(0).getDataString());
    }

    @Test
    public void testProjectPageIsRemembered() throws Exception {
        installBrowser(BROWSER, true);
        ChatGptLauncher.open(mActivity, mProjectId, null);
        Assert.assertEquals(PROJECT_URL, mActivity.mStarted.get(0).getDataString());
        mController.pause().resume();
        ChatGptLauncher.openLastOrChoose(mActivity);
        Assert.assertEquals(PROJECT_URL, mActivity.mStarted.get(1).getDataString());
        Assert.assertNull(mBookmarks.getLastProject());
    }

    @Test
    public void testEmptyPickerOpensSettings() {
        mBookmarks.reset();
        ChatGptPickerDialogFragment.show(mActivity);
        ChatGptPickerDialogFragment.show(mActivity);
        AlertDialog dialog = getDialog(ChatGptPickerDialogFragment.TAG);
        View empty = dialog.findViewById(R.id.chatgpt_empty);
        Assert.assertNotNull(empty);
        Assert.assertEquals(View.VISIBLE, empty.getVisibility());

        click(dialog, DialogInterface.BUTTON_NEUTRAL);
        Assert.assertEquals(1, mActivity.mStarted.size());
        ComponentName component = mActivity.mStarted.get(0).getComponent();
        Assert.assertNotNull(component);
        Assert.assertEquals(SettingsActivity.class.getName(), component.getClassName());
    }

    @Test
    public void testPickerSurvivesRecreation() {
        ChatGptPickerDialogFragment.show(mActivity);
        ((ViewGroup) getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list))
            .getChildAt(1).performClick();
        mController.recreate();
        mActivity = mController.get();
        ViewGroup list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        Assert.assertEquals(4, list.getChildCount());
    }

    @Test
    public void testPickerLoadsMoreConversationsByFive() {
        for (int i = 2; i <= 12; i++)
            Assert.assertTrue(mBookmarks.saveConversation(mProjectId, null, "Plan " + i, URL));
        ChatGptPickerDialogFragment.show(mActivity);
        ViewGroup list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        Assert.assertEquals("No project is selected", 2, list.getChildCount());

        // Start page, header, project page, five conversations and Load more.
        list.getChildAt(1).performClick();
        Assert.assertEquals(9, list.getChildCount());
        list.getChildAt(8).performClick();
        Assert.assertEquals(14, list.getChildCount());
        list.getChildAt(13).performClick();
        Assert.assertEquals("All twelve, without Load more", 15, list.getChildCount());
    }

    private String getTitle(ViewGroup list, int index) {
        View row = list.getChildAt(index);
        TextView title = row.findViewById(R.id.chatgpt_link_title);
        if (title == null) title = row.findViewById(R.id.chatgpt_project_name);
        return title.getText().toString();
    }

    @Test
    public void testConversationsWithoutProjectAreShownByDefault() {
        for (int i = 1; i <= 7; i++)
            Assert.assertTrue(mBookmarks.saveConversation(ChatGptBookmarks.UNASSIGNED_ID, null, "Loose " + i, URL));
        Assert.assertEquals("Not a project", 1, mBookmarks.getProjects().size());

        ChatGptPickerDialogFragment.show(mActivity);
        ViewGroup list = getDialog(ChatGptPickerDialogFragment.TAG).findViewById(R.id.chatgpt_list);
        // Start page, No project, five conversations, Load more and the project.
        Assert.assertEquals(9, list.getChildCount());
        Assert.assertEquals("No project", getTitle(list, 1));
        Assert.assertEquals("Loose 1", getTitle(list, 2));
        list.getChildAt(7).performClick();
        Assert.assertEquals(10, list.getChildCount());
        Assert.assertEquals("Loose 7", getTitle(list, 8));

        // Selecting the project only shows its own ones.
        list.getChildAt(9).performClick();
        Assert.assertEquals(5, list.getChildCount());
        Assert.assertEquals("Plan", getTitle(list, 4));
        list.getChildAt(1).performClick();
        Assert.assertEquals(9, list.getChildCount());
    }

    @Test
    public void testRememberedConversationWithoutProject() throws Exception {
        installBrowser(BROWSER, true);
        Assert.assertTrue(mBookmarks.saveConversation(ChatGptBookmarks.UNASSIGNED_ID, null, "Loose", URL));
        String id = mBookmarks.getUnassigned().conversations.get(0).id;
        ChatGptLauncher.open(mActivity, ChatGptBookmarks.UNASSIGNED_ID, id);
        mController.pause().resume();
        ChatGptLauncher.openLastOrChoose(mActivity);
        Assert.assertEquals(URL, mActivity.mStarted.get(1).getDataString());
    }

    @Test
    public void testFallbackForRemovedBookmarkOpensStartPage() throws Exception {
        installBrowser(BROWSER, true);
        mBookmarks.removeConversation(mProjectId, mConversationId);
        ChatGptLauncher.openTabOrHome(mActivity, mProjectId, mConversationId);
        Assert.assertEquals(HOME_URL, mActivity.mStarted.get(0).getDataString());
    }

    @Test
    public void testRepeatedLaunches() throws Exception {
        installBrowser(BROWSER, true);
        open();
        open();
        mController.pause();
        ShadowLooper.idleMainLooper();
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(LaunchGuard.TIMEOUT_MILLIS * 2));
        open();
        Assert.assertEquals("The tab is still shown", 1, mActivity.mStarted.size());

        mController.resume();
        open();
        Assert.assertEquals(2, mActivity.mStarted.size());
    }

    @Test
    public void testLaunchThatNeverCoversTheActivity() throws Exception {
        installBrowser(BROWSER, true);
        open();
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(LaunchGuard.TIMEOUT_MILLIS + 1));
        open();
        Assert.assertEquals(2, mActivity.mStarted.size());
    }

    @Test
    public void testNoBrowser() {
        open();
        AlertDialog dialog = getDialog(ChatGptFallbackDialogFragment.TAG);
        click(dialog, DialogInterface.BUTTON_POSITIVE);
        Assert.assertTrue(mActivity.mStarted.isEmpty());
        Assert.assertFalse(mActivity.isFinishing());
        Assert.assertFalse("Can be tried again", ChatGptLauncher.isLaunching());
    }

    @Test
    public void testBrowserWithoutCustomTabsNeedsConfirmation() throws Exception {
        installBrowser(BROWSER, false);
        open();
        Assert.assertTrue(mActivity.mStarted.isEmpty());
        click(getDialog(ChatGptFallbackDialogFragment.TAG), DialogInterface.BUTTON_NEGATIVE);
        Assert.assertTrue(mActivity.mStarted.isEmpty());

        open();
        click(getDialog(ChatGptFallbackDialogFragment.TAG), DialogInterface.BUTTON_POSITIVE);
        Assert.assertEquals(1, mActivity.mStarted.size());
        Assert.assertEquals(URL, mActivity.mStarted.get(0).getDataString());
        Assert.assertNotNull(mActivity.mStarted.get(0).getSelector());
    }

    /** Like when the browser is removed or disabled after it was found. */
    @Test
    public void testFailedLaunch() throws Exception {
        installBrowser(BROWSER, true);
        mActivity.mFails = true;
        open();
        AlertDialog dialog = getDialog(ChatGptFallbackDialogFragment.TAG);
        Assert.assertFalse(ChatGptLauncher.isLaunching());

        // The fallback can fail too.
        click(dialog, DialogInterface.BUTTON_POSITIVE);
        Assert.assertFalse(ChatGptLauncher.isLaunching());
    }

    @Test
    public void testRemovedBookmarkIsNotOpened() throws Exception {
        installBrowser(BROWSER, true);
        mBookmarks.removeConversation(mProjectId, mConversationId);
        open();
        Assert.assertTrue(mActivity.mStarted.isEmpty());
        Assert.assertNull(findDialog(ChatGptFallbackDialogFragment.TAG));
    }

}
