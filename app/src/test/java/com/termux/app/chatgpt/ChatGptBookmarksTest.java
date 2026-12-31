package com.termux.app.chatgpt;

import android.content.Context;

import com.termux.app.chatgpt.ChatGptProject.LocationType;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class ChatGptBookmarksTest {

    private static final String PROJECT_URL = "https://chatgpt.com/g/g-p-0123abcd/project";
    private static final String URL_1 = "https://chatgpt.com/c/00000000-0000-4000-8000-000000000001";
    private static final String URL_2 = "https://chatgpt.com/c/00000000-0000-4000-8000-000000000002";

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final ChatGptBookmarks mBookmarks = new ChatGptBookmarks(mContext);

    /** Reads the project with another instance, so that only stored values are seen. */
    private ChatGptProject read(int index) {
        return new ChatGptBookmarks(mContext).getProjects().get(index);
    }

    private ChatGptProject addProject(String name) {
        Assert.assertTrue(mBookmarks.saveProject(null, name, LocationType.NONE, "", ""));
        int index = mBookmarks.getProjects().size() - 1;
        Assert.assertTrue(mBookmarks.saveConversation(read(index).id, null, "First", URL_1));
        Assert.assertTrue(mBookmarks.saveConversation(read(index).id, null, "Second", URL_2));
        return read(index);
    }

    @Test
    public void testEmptyByDefault() {
        Assert.assertTrue(mBookmarks.getProjects().isEmpty());
        Assert.assertNull(mBookmarks.getLastProject());
    }

    @Test
    public void testPersistenceAndEditing() {
        Assert.assertTrue(mBookmarks.saveProject(null, " Demo \"1\" ", LocationType.LOCAL, "~/demo", PROJECT_URL));
        ChatGptProject project = read(0);
        Assert.assertEquals("Demo \"1\"", project.name);
        Assert.assertEquals(LocationType.LOCAL, project.locationType);
        Assert.assertEquals("~/demo", project.location);
        Assert.assertEquals(PROJECT_URL, project.url);

        Assert.assertTrue(mBookmarks.saveConversation(project.id, null, "Plan", URL_1));
        String conversationId = read(0).conversations.get(0).id;
        mBookmarks.rememberConversation(project.id, conversationId);

        Assert.assertTrue(mBookmarks.saveProject(project.id, "Renamed", LocationType.REMOTE, "host: any folder", ""));
        Assert.assertTrue(mBookmarks.saveConversation(project.id, conversationId, "New plan", URL_2));
        ChatGptProject edited = read(0);
        Assert.assertEquals("The id is stable", project.id, edited.id);
        Assert.assertEquals("Renamed", edited.name);
        Assert.assertEquals(LocationType.REMOTE, edited.locationType);
        Assert.assertEquals("host: any folder", edited.location);
        Assert.assertNull(edited.url);
        Assert.assertEquals(1, edited.conversations.size());
        ChatGptConversation remembered = edited.getRememberedConversation();
        Assert.assertNotNull(remembered);
        Assert.assertEquals(conversationId, remembered.id);
        Assert.assertEquals("New plan", remembered.name);
        Assert.assertEquals(URL_2, remembered.url);
    }

    @Test
    public void testInvalidValuesChangeNothing() {
        Assert.assertFalse(mBookmarks.saveProject(null, " ", LocationType.NONE, "", ""));
        Assert.assertFalse(mBookmarks.saveProject(null, "a\nb", LocationType.NONE, "", ""));
        Assert.assertFalse(mBookmarks.saveProject(null, "Demo", LocationType.LOCAL, "relative/folder", ""));
        Assert.assertFalse(mBookmarks.saveProject(null, "Demo", LocationType.REMOTE, "", ""));
        Assert.assertFalse(mBookmarks.saveProject(null, "Demo", LocationType.NONE, "", URL_1));
        Assert.assertFalse(mBookmarks.saveProject("unknown", "Demo", LocationType.NONE, "", ""));
        Assert.assertTrue(mBookmarks.getProjects().isEmpty());

        ChatGptProject project = addProject("Demo");
        Assert.assertFalse(mBookmarks.saveConversation(project.id, null, "Shared", "https://chatgpt.com/share/00000000"));
        Assert.assertFalse(mBookmarks.saveConversation(project.id, null, "", URL_1));
        Assert.assertFalse(mBookmarks.saveConversation(project.id, "unknown", "Plan", URL_1));
        Assert.assertFalse(mBookmarks.saveConversation("unknown", null, "Plan", URL_1));
        Assert.assertEquals(2, read(0).conversations.size());
    }

    @Test
    public void testEachProjectRemembersItsConversation() {
        ChatGptProject first = addProject("Same name");
        ChatGptProject second = addProject("Same name");
        Assert.assertNotEquals(first.id, second.id);

        mBookmarks.rememberConversation(first.id, first.conversations.get(1).id);
        mBookmarks.rememberConversation(second.id, second.conversations.get(0).id);
        // Belongs to the other project.
        mBookmarks.rememberConversation(first.id, second.conversations.get(0).id);

        Assert.assertEquals(first.conversations.get(1).id, read(0).getRememberedConversation().id);
        Assert.assertEquals(second.conversations.get(0).id, read(1).getRememberedConversation().id);
        Assert.assertEquals(second.id, mBookmarks.getLastProject().id);
    }

    @Test
    public void testRemovedSelectionIsForgotten() {
        ChatGptProject first = addProject("First");
        ChatGptProject second = addProject("Second");
        mBookmarks.rememberConversation(first.id, first.conversations.get(0).id);

        mBookmarks.removeConversation(first.id, first.conversations.get(1).id);
        Assert.assertNotNull("Another one was removed", mBookmarks.getLastProject());
        mBookmarks.removeConversation(first.id, first.conversations.get(0).id);
        Assert.assertNull(read(0).getRememberedConversation());
        Assert.assertNull(mBookmarks.getLastProject());

        mBookmarks.rememberConversation(second.id, second.conversations.get(0).id);
        mBookmarks.removeProject(second.id);
        Assert.assertNull(mBookmarks.getLastProject());
        Assert.assertEquals(1, mBookmarks.getProjects().size());
        Assert.assertEquals(first.id, read(0).id);
    }

    @Test
    public void testReset() {
        ChatGptProject project = addProject("Demo");
        mBookmarks.rememberConversation(project.id, project.conversations.get(0).id);
        mBookmarks.reset();
        Assert.assertTrue(mBookmarks.getProjects().isEmpty());
        Assert.assertNull(mBookmarks.getLastProject());
    }

    @Test
    public void testDamagedDataIsIgnored() {
        for (String json : new String[]{"", "{", "[1]", "[{\"id\":\"x\"}]"}) {
            mContext.getSharedPreferences(ChatGptBookmarks.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().putString(ChatGptBookmarks.KEY_PROJECTS, json).commit();
            Assert.assertTrue(json, mBookmarks.getProjects().isEmpty());
        }
    }

}
