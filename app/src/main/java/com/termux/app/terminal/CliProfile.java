package com.termux.app.terminal;

import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.file.TermuxFileUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** A launch configuration. WATTS retains separate local and remote configurations under one ID. */
public final class CliProfile {
    public static final String WATTS = "watts";
    public static final String CODEX = "codex";
    public static final String CLAUDE = "claude";

    private static final Pattern COMMAND_NAME = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.+-]*");

    public final String id;
    public final String name;
    public final LaunchMode mode;
    public final String executable;
    public final List<String> arguments;
    public final String directory;
    public final SshDestination host;

    public CliProfile(String id, String name, LaunchMode mode, String executable, List<String> arguments,
                      String directory, SshDestination host) {
        this.id = id;
        this.name = name;
        this.mode = mode;
        this.executable = executable;
        this.arguments = Collections.unmodifiableList(new ArrayList<>(arguments));
        this.directory = directory;
        this.host = mode == LaunchMode.CLOUD ? host : null;
    }

    public boolean isBuiltIn() {
        return WATTS.equals(id) || CODEX.equals(id) || CLAUDE.equals(id);
    }

    File localExecutable() {
        return COMMAND_NAME.matcher(executable).matches()
            ? new File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, executable)
            : new File(TermuxFileUtils.getExpandedTermuxPath(executable));
    }

    boolean isLocalAvailable() {
        return WattsCommand.isRunnable(localExecutable());
    }

    String localDirectory() {
        return directory.isEmpty() ? null : TermuxFileUtils.getExpandedTermuxPath(directory);
    }

    public boolean isValid() {
        if (!id.matches("[A-Za-z0-9_-]+") || name.trim().isEmpty() || !singleLine(name) || mode == LaunchMode.ASK ||
            !isValidExecutable(mode, executable) || !singleLine(directory)) return false;
        if (!directory.isEmpty() && (mode == LaunchMode.LOCAL ? !new File(localDirectory()).isAbsolute() :
            !isRemotePath(directory))) return false;
        for (String argument : arguments)
            if (argument.indexOf(0) >= 0) return false;
        return true;
    }

    static boolean isValidExecutable(LaunchMode mode, String executable) {
        if (!singleLine(executable) || executable.endsWith("/")) return false;
        return COMMAND_NAME.matcher(executable).matches() || (mode == LaunchMode.LOCAL ?
            new File(TermuxFileUtils.getExpandedTermuxPath(executable)).isAbsolute() : isRemotePath(executable));
    }

    private static boolean isRemotePath(String value) {
        return value.startsWith("/") || value.startsWith("~/");
    }

    private static boolean singleLine(String value) {
        for (int i = 0; i < value.length(); i++)
            if (Character.isISOControl(value.charAt(i))) return false;
        return true;
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("name", name).put("mode", mode.getValue())
            .put("executable", executable).put("arguments", new JSONArray(arguments))
            .put("directory", directory).put("host", host == null ? "" : host.toString());
    }

    static CliProfile fromJson(JSONObject value) throws JSONException {
        List<String> arguments = new ArrayList<>();
        JSONArray array = value.getJSONArray("arguments");
        for (int i = 0; i < array.length(); i++) arguments.add(array.getString(i));
        return new CliProfile(value.getString("id"), value.getString("name"),
            LaunchMode.of(value.getString("mode")), value.getString("executable"), arguments,
            value.getString("directory"), SshDestination.parse(value.optString("host")));
    }

    CliProfile withHost(SshDestination destination) {
        return new CliProfile(id, name, mode, executable, arguments, directory, destination);
    }
}
