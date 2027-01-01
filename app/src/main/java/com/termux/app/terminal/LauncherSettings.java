package com.termux.app.terminal;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.file.TermuxFileUtils;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;

/**
 * The settings of the WATTS and ssh launchers. This is the only place that stores or resolves them.
 *
 * The local executable is the one set here, or else the {@link #KEY_WATTS_CLI_PATH} property, or else
 * {@link #DEFAULT_LOCAL_EXECUTABLE}. The properties file and the ssh config belong to the user, and are only
 * read. No passwords or keys are stored. Check docs/shortcut-bar.md.
 */
public final class LauncherSettings {

    /** What the WATTS shortcut does. The values are stored, and also used by the settings screen. */
    public enum LaunchMode {
        ASK("ask"),
        CLOUD("cloud"),
        LOCAL("local");

        private final String mValue;

        LaunchMode(String value) {
            mValue = value;
        }

        @NonNull
        public String getValue() {
            return mValue;
        }

        /** Get the mode for {@code value}, or {@link #ASK} if it is not known. */
        @NonNull
        public static LaunchMode of(@Nullable String value) {
            for (LaunchMode mode : values())
                if (mode.mValue.equals(value)) return mode;
            return ASK;
        }
    }

    /** The {@code termux.properties} key for the path of the WATTS CLI executable. */
    public static final String KEY_WATTS_CLI_PATH = "watts-cli-path";
    public static final String DEFAULT_LOCAL_EXECUTABLE = "$PREFIX/bin/watts-cli";
    public static final String DEFAULT_REMOTE_EXECUTABLE = "watts-cli";

    @VisibleForTesting
    static final String PREFERENCES_NAME = "omaterm_launcher";
    private static final String KEY_LAUNCH_MODE = "watts_launch_mode";
    private static final String KEY_LOCAL_EXECUTABLE = "watts_local_executable";
    private static final String KEY_REMOTE_HOST = "watts_remote_host";
    private static final String KEY_REMOTE_EXECUTABLE = "watts_remote_executable";
    private static final String KEY_SAVED_HOSTS = "ssh_saved_hosts";
    private static final String KEY_DEFAULT_SSH_HOST = "ssh_default_host";

    private static final File SSH_CONFIG_FILE = new File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".ssh/config");

    private static final String LOG_TAG = "LauncherSettings";

    // Settings and the terminal service share the main process. This token invalidates
    // workspace selections and pending writes even when the stored mode was already ASK.
    static Object launchModeRevision = new Object();

    private final SharedPreferences mPreferences;
    private final File mSshConfigFile;

    public LauncherSettings(@NonNull Context context) {
        this(context, SSH_CONFIG_FILE);
    }

    @VisibleForTesting
    LauncherSettings(@NonNull Context context, @NonNull File sshConfigFile) {
        mPreferences = context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        mSshConfigFile = sshConfigFile;
    }

    private void putString(@NonNull String key, @Nullable String value) {
        // A null value removes the key.
        mPreferences.edit().putString(key, value == null || value.isEmpty() ? null : value).apply();
    }



    @NonNull
    public LaunchMode getLaunchMode() {
        return LaunchMode.of(mPreferences.getString(KEY_LAUNCH_MODE, null));
    }

    public void setLaunchMode(@NonNull LaunchMode mode) {
        if (mode != getLaunchMode()) launchModeRevision = new Object();
        putString(KEY_LAUNCH_MODE, mode.getValue());
    }

    public void resetLaunchMode() {
        launchModeRevision = new Object();
        putString(KEY_LAUNCH_MODE, null);
    }



    /** Get the path set in the app, or {@code null} if there is none. */
    @Nullable
    public String getLocalExecutable() {
        return mPreferences.getString(KEY_LOCAL_EXECUTABLE, null);
    }

    /**
     * Set the path of the local executable, which does not need to exist yet. An empty one removes the setting.
     *
     * @return Returns {@code false} if {@code path} is not valid, in which case the setting is not changed.
     */
    public boolean setLocalExecutable(@Nullable String path) {
        path = path == null ? "" : path.trim();
        if (!path.isEmpty() && !isValidLocalExecutable(path)) return false;
        putString(KEY_LOCAL_EXECUTABLE, path);
        return true;
    }

    private static boolean isValidLocalExecutable(@NonNull String path) {
        for (int i = 0; i < path.length(); i++)
            if (Character.isISOControl(path.charAt(i))) return false;
        return !path.endsWith("/") && new File(TermuxFileUtils.getExpandedTermuxPath(path)).isAbsolute();
    }

    /** Get the local executable to run, where {@code propertyValue} is that of {@link #KEY_WATTS_CLI_PATH}. */
    @NonNull
    public File resolveLocalExecutable(@Nullable String propertyValue) {
        String path = getLocalExecutable();
        if (path == null) path = propertyValue == null ? "" : propertyValue.trim();
        return new File(TermuxFileUtils.getExpandedTermuxPath(path.isEmpty() ? DEFAULT_LOCAL_EXECUTABLE : path));
    }

    /** Read the value of {@link #KEY_WATTS_CLI_PATH}, or {@code null} if it is not set. */
    @Nullable
    public static String readLocalExecutableProperty() {
        // Read from disk since only keys known to upstream are cached. Will be null if file is malformed.
        Properties properties = TermuxAppSharedProperties.getProperties().getProperties(false);
        return properties == null ? null : properties.getProperty(KEY_WATTS_CLI_PATH);
    }



    /** Get the host for WATTS Cloud, or {@code null} if none has been chosen. */
    @Nullable
    public SshDestination getRemoteHost() {
        return SshDestination.parse(mPreferences.getString(KEY_REMOTE_HOST, null));
    }

    public void setRemoteHost(@Nullable SshDestination host) {
        putString(KEY_REMOTE_HOST, host == null ? null : host.toString());
    }

    @NonNull
    public String getRemoteExecutable() {
        String executable = mPreferences.getString(KEY_REMOTE_EXECUTABLE, null);
        return executable == null ? DEFAULT_REMOTE_EXECUTABLE : executable;
    }

    /**
     * Set the remote executable. An empty one restores the default.
     *
     * @return Returns {@code false} if {@code executable} is not valid, in which case the setting is not changed.
     */
    public boolean setRemoteExecutable(@Nullable String executable) {
        executable = executable == null ? "" : executable.trim();
        if (!executable.isEmpty() && !WattsCommand.isValidRemoteExecutable(executable)) return false;
        // The settings dialog is filled with the default, so confirming it must not store it as a custom one.
        putString(KEY_REMOTE_EXECUTABLE, DEFAULT_REMOTE_EXECUTABLE.equals(executable) ? null : executable);
        return true;
    }



    /**
     * Get the host that the ssh shortcut connects to, or {@code null} if it should ask. It is independent of
     * {@link #getRemoteHost()}. A host that is no longer saved or in the ssh config is not used.
     */
    @Nullable
    public SshDestination getDefaultSshHost() {
        SshDestination host = SshDestination.parse(mPreferences.getString(KEY_DEFAULT_SSH_HOST, null));
        return host != null && getHosts().contains(host.toString()) ? host : null;
    }

    /** Set the default ssh host, which must be one of {@link #getHosts()} to be used. */
    public void setDefaultSshHost(@Nullable SshDestination host) {
        putString(KEY_DEFAULT_SSH_HOST, host == null ? null : host.toString());
    }



    /** Get the hosts of the user's ssh config, followed by the saved ones that are not in it. */
    @NonNull
    public List<String> getHosts() {
        LinkedHashSet<String> hosts = new LinkedHashSet<>(getConfigHosts());
        hosts.addAll(getSavedHosts());
        return new ArrayList<>(hosts);
    }

    @NonNull
    public List<String> getConfigHosts() {
        if (!mSshConfigFile.isFile()) return Collections.emptyList();

        try (Reader reader = new InputStreamReader(new FileInputStream(mSshConfigFile), StandardCharsets.UTF_8)) {
            return SshDestination.readConfigHosts(reader);
        } catch (IOException e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to read ssh config", e);
            return Collections.emptyList();
        }
    }

    @NonNull
    public List<String> getSavedHosts() {
        String value = mPreferences.getString(KEY_SAVED_HOSTS, null);
        if (value == null) return Collections.emptyList();
        return new ArrayList<>(Arrays.asList(value.split("\n")));
    }

    private void setSavedHosts(@NonNull Collection<String> hosts) {
        // A valid destination cannot contain a newline.
        StringBuilder value = new StringBuilder();
        for (String host : new LinkedHashSet<>(hosts)) {
            if (value.length() > 0) value.append('\n');
            value.append(host);
        }
        putString(KEY_SAVED_HOSTS, value.toString());
    }

    public void addSavedHost(@NonNull SshDestination host) {
        List<String> hosts = new ArrayList<>(getSavedHosts());
        hosts.add(host.toString());
        setSavedHosts(hosts);
    }

    /** Save a host that was entered to connect to it, unless it is already known. */
    void saveHostIfUnknown(@NonNull SshDestination host) {
        if (!getHosts().contains(host.toString())) addSavedHost(host);
    }

    /** Replace a saved host. The remembered hosts of ssh and WATTS Cloud follow the change if they use it. */
    public void replaceSavedHost(@NonNull String oldHost, @NonNull SshDestination newHost) {
        List<String> hosts = new ArrayList<>(getSavedHosts());
        int index = hosts.indexOf(oldHost);
        if (index < 0) return;

        hosts.set(index, newHost.toString());
        setSavedHosts(hosts);
        updateRememberedHosts(oldHost, newHost);
    }

    /** Remove a saved host. If ssh or WATTS Cloud remember it, then their host must be chosen again. */
    public void removeSavedHost(@NonNull String host) {
        List<String> hosts = new ArrayList<>(getSavedHosts());
        if (!hosts.remove(host)) return;

        setSavedHosts(hosts);
        updateRememberedHosts(host, null);
    }

    private void updateRememberedHosts(@NonNull String oldHost, @Nullable SshDestination newHost) {
        // Still available under the same name.
        if (getConfigHosts().contains(oldHost)) return;

        // Compare the stored values, since the getter of the default ssh host already ignores a removed one.
        if (oldHost.equals(mPreferences.getString(KEY_REMOTE_HOST, null))) setRemoteHost(newHost);
        if (oldHost.equals(mPreferences.getString(KEY_DEFAULT_SSH_HOST, null))) setDefaultSshHost(newHost);
    }

}
