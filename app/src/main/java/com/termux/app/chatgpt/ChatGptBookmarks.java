package com.termux.app.chatgpt;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.app.chatgpt.ChatGptProject.LocationType;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.file.TermuxFileUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Stores the ChatGPT projects and conversations that the user has entered, in the private preferences of the app.
 * This is the only place that changes them. The URLs are private, and must not be logged. Should be used on the main
 * thread. Check docs/chatgpt.md.
 */
public final class ChatGptBookmarks {

    @VisibleForTesting
    static final String PREFERENCES_NAME = "omaterm_chatgpt";
    @VisibleForTesting
    static final String KEY_PROJECTS = "projects";
    private static final String KEY_LAST_PROJECT = "last_project";
    private static final String KEY_LAST_PAGE = "last_page";
    private static final String KEY_UNASSIGNED = "unassigned";

    /** Holds the conversations without a project. It is used like a project, but is not one of {@link #getProjects}. */
    public static final String UNASSIGNED_ID = "unassigned";

    public static final int MAX_TEXT_LENGTH = 200;

    private static final String LOG_TAG = "ChatGptBookmarks";

    private final SharedPreferences mPreferences;

    public ChatGptBookmarks(@NonNull Context context) {
        mPreferences = context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }



    /** Whether {@code text} can be used as a name or remote label. */
    public static boolean isValidText(@NonNull String text) {
        text = text.trim();
        if (text.isEmpty() || text.length() > MAX_TEXT_LENGTH) return false;
        for (int i = 0; i < text.length(); i++)
            if (Character.isISOControl(text.charAt(i))) return false;
        return true;
    }

    /** A local folder must be an absolute path, but does not need to exist. A remote label can be any text. */
    public static boolean isValidLocation(@NonNull LocationType type, @NonNull String location) {
        if (type == LocationType.NONE) return true;
        if (!isValidText(location)) return false;
        return type == LocationType.REMOTE ||
            new File(TermuxFileUtils.getExpandedTermuxPath(location.trim())).isAbsolute();
    }



    @NonNull
    public List<ChatGptProject> getProjects() {
        List<ChatGptProject> projects = new ArrayList<>();
        String json = mPreferences.getString(KEY_PROJECTS, null);
        if (json == null) return projects;

        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++)
                projects.add(readProject(array.getJSONObject(i)));
        } catch (JSONException e) {
            // The message can contain the value.
            Logger.logError(LOG_TAG, "The stored bookmarks are invalid");
            projects.clear();
        }
        return projects;
    }

    @Nullable
    public ChatGptProject getProject(@Nullable String projectId) {
        if (UNASSIGNED_ID.equals(projectId)) return getUnassigned();
        for (ChatGptProject project : getProjects())
            if (project.id.equals(projectId)) return project;
        return null;
    }

    /** Get the conversations without a project, which may be none. */
    @NonNull
    public ChatGptProject getUnassigned() {
        String json = mPreferences.getString(KEY_UNASSIGNED, null);
        if (json != null) {
            try {
                return readProject(new JSONObject(json));
            } catch (JSONException e) {
                Logger.logError(LOG_TAG, "The stored bookmarks are invalid");
            }
        }
        return new ChatGptProject(UNASSIGNED_ID, "", LocationType.NONE, "", null, new ArrayList<>(), null);
    }

    /** Get the project of the conversation that was last opened, or {@code null} if one of them has been removed. */
    @Nullable
    public ChatGptProject getLastProject() {
        ChatGptProject project = getProject(mPreferences.getString(KEY_LAST_PROJECT, null));
        return project == null || project.getRememberedConversation() == null ? null : project;
    }

    /** Remember a conversation as the last one of its project, and as the last one of all. */
    public void rememberConversation(@NonNull String projectId, @NonNull String conversationId) {
        ChatGptProject project = getProject(projectId);
        if (project == null || project.getConversation(conversationId) == null) return;
        replaceProject(new ChatGptProject(project.id, project.name, project.locationType, project.location,
            project.url, project.conversations, conversationId));
        mPreferences.edit().putString(KEY_LAST_PROJECT, projectId).remove(KEY_LAST_PAGE).apply();
    }

    /** Null means use the remembered conversation. An empty string represents the start page. */
    @Nullable
    String getLastPage() {
        return mPreferences.getString(KEY_LAST_PAGE, null);
    }

    void rememberPage(@Nullable String projectId) {
        mPreferences.edit().putString(KEY_LAST_PAGE, projectId == null ? "" : projectId).apply();
    }

    /**
     * Add a project, or change the name and link of an existing one. Any other stored data of it is kept.
     *
     * @return Like {@link #saveProject(String, String, LocationType, String, String)}.
     */
    public boolean saveProject(@Nullable String projectId, @NonNull String name, @Nullable String url) {
        ChatGptProject project = projectId == null ? null : getProject(projectId);
        if (project == null) return saveProject(projectId, name, LocationType.NONE, "", url);
        return saveProject(projectId, name, project.locationType, project.location, url);
    }

    /**
     * Add a project, or change an existing one, which keeps its conversations.
     *
     * @param projectId The project to change, or {@code null} to add one.
     * @param url The private URL of the project. Can be empty.
     * @return Returns {@code false} if a value is not valid or the project does not exist, and then changes nothing.
     */
    public boolean saveProject(@Nullable String projectId, @NonNull String name, @NonNull LocationType locationType,
                               @NonNull String location, @Nullable String url) {
        boolean hasUrl = url != null && !url.trim().isEmpty();
        String parsedUrl = ChatGptUrl.parseProject(url);
        if (UNASSIGNED_ID.equals(projectId)) return false;
        // Stored locations are not checked again, so that a project with an old one can still be edited.
        ChatGptProject existing = projectId == null ? null : getProject(projectId);
        boolean isKeptLocation = existing != null && existing.locationType == locationType &&
            existing.location.equals(location);
        if (!isValidText(name) || !(isKeptLocation || isValidLocation(locationType, location)) ||
            (hasUrl && parsedUrl == null)) return false;

        name = name.trim();
        location = locationType == LocationType.NONE ? "" : location.trim();
        if (projectId == null) {
            List<ChatGptProject> projects = getProjects();
            projects.add(new ChatGptProject(createId(), name, locationType, location, parsedUrl, new ArrayList<>(), null));
            setProjects(projects);
            return true;
        }

        ChatGptProject project = getProject(projectId);
        if (project == null) return false;
        replaceProject(new ChatGptProject(projectId, name, locationType, location, parsedUrl,
            project.conversations, project.rememberedId));
        return true;
    }

    public void removeProject(@NonNull String projectId) {
        List<ChatGptProject> projects = getProjects();
        for (int i = 0; i < projects.size(); i++) {
            if (!projects.get(i).id.equals(projectId)) continue;
            projects.remove(i);
            setProjects(projects);
            return;
        }
    }

    /**
     * Add a conversation to a project, or change an existing one.
     *
     * @param conversationId The conversation to change, or {@code null} to add one.
     * @return Returns {@code false} if a value is not valid or something does not exist, and then changes nothing.
     */
    public boolean saveConversation(@NonNull String projectId, @Nullable String conversationId, @NonNull String name,
                                    @NonNull String url) {
        ChatGptProject project = getProject(projectId);
        String parsedUrl = ChatGptUrl.parseConversation(url);
        if (project == null || parsedUrl == null || !isValidText(name)) return false;

        List<ChatGptConversation> conversations = new ArrayList<>(project.conversations);
        if (conversationId == null) {
            conversations.add(new ChatGptConversation(createId(), name.trim(), parsedUrl));
        } else {
            ChatGptConversation oldConversation = project.getConversation(conversationId);
            if (oldConversation == null) return false;
            conversations.set(conversations.indexOf(oldConversation),
                new ChatGptConversation(conversationId, name.trim(), parsedUrl));
        }
        replaceConversations(project, conversations);
        return true;
    }

    /** Remove a conversation. If it is the remembered one, then the project has none until another is opened. */
    public void removeConversation(@NonNull String projectId, @NonNull String conversationId) {
        ChatGptProject project = getProject(projectId);
        ChatGptConversation conversation = project == null ? null : project.getConversation(conversationId);
        if (conversation == null) return;

        List<ChatGptConversation> conversations = new ArrayList<>(project.conversations);
        conversations.remove(conversation);
        replaceConversations(project, conversations);
    }

    /** Remove all projects, conversations and remembered selections. Nothing changes in ChatGPT or the browser. */
    public void reset() {
        mPreferences.edit().clear().apply();
    }



    @NonNull
    private static String createId() {
        return UUID.randomUUID().toString();
    }

    private void replaceConversations(@NonNull ChatGptProject project, @NonNull List<ChatGptConversation> conversations) {
        replaceProject(new ChatGptProject(project.id, project.name, project.locationType, project.location,
            project.url, conversations, project.rememberedId));
    }

    private void replaceProject(@NonNull ChatGptProject newProject) {
        if (UNASSIGNED_ID.equals(newProject.id)) {
            try {
                mPreferences.edit().putString(KEY_UNASSIGNED, writeProject(newProject).toString()).apply();
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            return;
        }
        List<ChatGptProject> projects = getProjects();
        for (int i = 0; i < projects.size(); i++)
            if (projects.get(i).id.equals(newProject.id)) projects.set(i, newProject);
        setProjects(projects);
    }

    private void setProjects(@NonNull List<ChatGptProject> projects) {
        JSONArray array = new JSONArray();
        try {
            for (ChatGptProject project : projects) array.put(writeProject(project));
        } catch (JSONException e) {
            // Only thrown for null keys and numbers that are not finite.
            throw new IllegalStateException(e);
        }
        mPreferences.edit().putString(KEY_PROJECTS, array.toString()).apply();
    }

    @NonNull
    private static JSONObject writeProject(@NonNull ChatGptProject project) throws JSONException {
        JSONArray conversations = new JSONArray();
        for (ChatGptConversation conversation : project.conversations) {
            conversations.put(new JSONObject()
                .put("id", conversation.id)
                .put("name", conversation.name)
                .put("url", conversation.url));
        }

        // Null values are omitted.
        ChatGptConversation remembered = project.getRememberedConversation();
        return new JSONObject()
            .put("id", project.id)
            .put("name", project.name)
            .put("location_type", project.locationType.getValue())
            .put("location", project.location)
            .putOpt("url", project.url)
            .putOpt("remembered", remembered == null ? null : remembered.id)
            .put("conversations", conversations);
    }

    @NonNull
    private static ChatGptProject readProject(@NonNull JSONObject json) throws JSONException {
        List<ChatGptConversation> conversations = new ArrayList<>();
        JSONArray array = json.getJSONArray("conversations");
        for (int i = 0; i < array.length(); i++) {
            JSONObject conversation = array.getJSONObject(i);
            conversations.add(new ChatGptConversation(conversation.getString("id"), conversation.getString("name"),
                conversation.getString("url")));
        }
        return new ChatGptProject(json.getString("id"), json.getString("name"),
            LocationType.of(json.optString("location_type")), json.optString("location"),
            json.has("url") ? json.getString("url") : null, conversations,
            json.has("remembered") ? json.getString("remembered") : null);
    }

}
