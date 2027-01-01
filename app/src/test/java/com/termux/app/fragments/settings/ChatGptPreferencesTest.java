package com.termux.app.fragments.settings;

import android.content.Context;
import android.content.DialogInterface;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.preference.Preference;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.chatgpt.ChatGptBookmarks;
import com.termux.app.chatgpt.ChatGptProject;
import com.termux.app.chatgpt.ChatGptProject.LocationType;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;

/** Checks adding, editing and removing bookmarks in the settings. */
@RunWith(RobolectricTestRunner.class)
public class ChatGptPreferencesTest {

    private static final String URL = "https://chatgpt.com/c/00000000-0000-4000-8000-000000000001";

    private static final String PROJECT_URL = "https://chatgpt.com/g/g-p-0123abcd/project";

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final ChatGptBookmarks mBookmarks = new ChatGptBookmarks(mContext);
    private ActivityController<SettingsActivity> mController;

    @Before
    public void setUp() {
        mController = Robolectric.buildActivity(SettingsActivity.class,
            SettingsActivity.newInstance(mContext, SettingsActivity.PAGE_CHATGPT)).setup();
        ShadowLooper.idleMainLooper();
        mController.get().getSupportFragmentManager().beginTransaction()
            .replace(R.id.settings, new ChatGptPreferencesFragment()).commitNow();
    }

    private ChatGptPreferencesFragment getPage() {
        return (ChatGptPreferencesFragment) mController.get().getSupportFragmentManager().findFragmentById(R.id.settings);
    }

    private void clickPreference(String key) {
        Preference preference = getPage().findPreference(key);
        Assert.assertNotNull(key, preference);
        preference.performClick();
        ShadowLooper.idleMainLooper();
    }

    private AlertDialog getDialog(String tag) {
        DialogFragment fragment = (DialogFragment) mController.get().getSupportFragmentManager().findFragmentByTag(tag);
        Assert.assertNotNull(tag, fragment);
        return (AlertDialog) fragment.requireDialog();
    }

    private void assertClosed(String tag) {
        Assert.assertNull(tag, mController.get().getSupportFragmentManager().findFragmentByTag(tag));
    }

    private static void click(AlertDialog dialog, int button) {
        dialog.getButton(button).performClick();
        ShadowLooper.idleMainLooper();
    }

    private static EditText field(AlertDialog dialog, int id) {
        EditText field = dialog.findViewById(id);
        Assert.assertNotNull(field);
        return field;
    }

    private ChatGptProject addProject() {
        Assert.assertTrue(mBookmarks.saveProject(null, "Demo", LocationType.NONE, "", ""));
        ChatGptPreferencesFragment.notifyChanged(mController.get().getSupportFragmentManager());
        ShadowLooper.idleMainLooper();
        return mBookmarks.getProjects().get(0);
    }

    @Test
    public void testAddProjectAndConversation() {
        clickPreference(ChatGptPreferencesFragment.KEY_ADD_PROJECT);
        AlertDialog dialog = getDialog(ChatGptEditDialogFragment.TAG);
        click(dialog, DialogInterface.BUTTON_POSITIVE);
        Assert.assertNotNull("Needs a name", field(dialog, R.id.chatgpt_edit_name).getError());
        Assert.assertTrue(dialog.isShowing());

        field(dialog, R.id.chatgpt_edit_name).setText("Demo");
        click(dialog, DialogInterface.BUTTON_POSITIVE);
        Assert.assertNotNull("Needs a link", field(dialog, R.id.chatgpt_edit_url).getError());
        field(dialog, R.id.chatgpt_edit_url).setText(PROJECT_URL);
        click(dialog, DialogInterface.BUTTON_POSITIVE);
        assertClosed(ChatGptEditDialogFragment.TAG);

        ChatGptProject project = mBookmarks.getProjects().get(0);
        Assert.assertEquals("Demo", project.name);
        Assert.assertEquals(PROJECT_URL, project.url);
        Assert.assertEquals(LocationType.NONE, project.locationType);

        clickPreference(ChatGptPreferencesFragment.KEY_ADD_CONVERSATION_PREFIX + project.id);
        dialog = getDialog(ChatGptEditDialogFragment.TAG);
        field(dialog, R.id.chatgpt_edit_name).setText("Plan");
        field(dialog, R.id.chatgpt_edit_url).setText("https://chatgpt.com/share/00000000");
        click(dialog, DialogInterface.BUTTON_POSITIVE);
        Assert.assertNotNull("Public links are rejected", field(dialog, R.id.chatgpt_edit_url).getError());
        field(dialog, R.id.chatgpt_edit_url).setText(URL);
        click(dialog, DialogInterface.BUTTON_POSITIVE);

        project = mBookmarks.getProjects().get(0);
        Assert.assertEquals(URL, project.conversations.get(0).url);
        Assert.assertNotNull(getPage().findPreference(
            ChatGptPreferencesFragment.KEY_CONVERSATION_PREFIX + project.conversations.get(0).id));
    }

    @Test
    public void testInputSurvivesRecreationAndStoredDataIsKept() {
        // Stored by an earlier version, with a location that can no longer be entered.
        Assert.assertTrue(mBookmarks.saveProject(null, "Demo", LocationType.REMOTE, "host:demo", ""));
        ChatGptPreferencesFragment.notifyChanged(mController.get().getSupportFragmentManager());
        ShadowLooper.idleMainLooper();
        ChatGptProject project = mBookmarks.getProjects().get(0);
        clickPreference(ChatGptPreferencesFragment.KEY_PROJECT_PREFIX + project.id);
        AlertDialog dialog = getDialog(ChatGptEditDialogFragment.TAG);
        field(dialog, R.id.chatgpt_edit_name).setText("Renamed");

        mController.recreate();
        ShadowLooper.idleMainLooper();
        dialog = getDialog(ChatGptEditDialogFragment.TAG);
        Assert.assertEquals("Renamed", field(dialog, R.id.chatgpt_edit_name).getText().toString());

        click(dialog, DialogInterface.BUTTON_POSITIVE);
        ChatGptProject edited = mBookmarks.getProjects().get(0);
        Assert.assertEquals(project.id, edited.id);
        Assert.assertEquals("Renamed", edited.name);
        Assert.assertEquals(LocationType.REMOTE, edited.locationType);
        Assert.assertEquals("host:demo", edited.location);
    }

    @Test
    public void testRemoveNeedsConfirmation() {
        ChatGptProject project = addProject();
        String key = ChatGptPreferencesFragment.KEY_PROJECT_PREFIX + project.id;
        clickPreference(key);
        click(getDialog(ChatGptEditDialogFragment.TAG), DialogInterface.BUTTON_NEUTRAL);
        click(getDialog(ChatGptRemoveDialogFragment.TAG), DialogInterface.BUTTON_NEGATIVE);
        Assert.assertEquals(1, mBookmarks.getProjects().size());

        clickPreference(key);
        click(getDialog(ChatGptEditDialogFragment.TAG), DialogInterface.BUTTON_NEUTRAL);
        click(getDialog(ChatGptRemoveDialogFragment.TAG), DialogInterface.BUTTON_POSITIVE);
        Assert.assertTrue(mBookmarks.getProjects().isEmpty());
        Assert.assertNull(getPage().findPreference(key));
    }

    @Test
    public void testReset() {
        Preference reset = getPage().findPreference(ChatGptPreferencesFragment.KEY_RESET);
        Assert.assertNotNull(reset);
        Assert.assertFalse(reset.isEnabled());

        addProject();
        clickPreference(ChatGptPreferencesFragment.KEY_RESET);
        click(getDialog(ChatGptRemoveDialogFragment.TAG), DialogInterface.BUTTON_POSITIVE);
        Assert.assertTrue(mBookmarks.getProjects().isEmpty());
    }

}
