package com.termux.app.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A validated {@code [user@]host[:port]} ssh destination.
 *
 * Only a conservative set of characters is accepted. The value is passed to ssh as an argument and never
 * through a shell, but ssh may itself expand the user and host in {@code ProxyCommand} or {@code Match exec}
 * commands of the user's ssh config, so shell metacharacters must be rejected as well.
 */
public final class SshDestination {

    private static final int MAX_LENGTH = 320;

    private static final String USER_REGEX = "[A-Za-z0-9_][A-Za-z0-9_.+-]*";
    private static final String HOST_REGEX = "[A-Za-z0-9_][A-Za-z0-9_.-]*";
    private static final String IPV6_REGEX = "[0-9A-Fa-f.]*:[0-9A-Fa-f:.]*(?:%[A-Za-z0-9_.-]+)?";

    private static final Pattern DESTINATION_PATTERN = Pattern.compile(
        "(?:(" + USER_REGEX + ")@)?(?:(" + HOST_REGEX + ")|\\[(" + IPV6_REGEX + ")\\])(?::([0-9]{1,5}))?");

    private static final Pattern HOST_PATTERN = Pattern.compile(HOST_REGEX);

    private static final Pattern CONFIG_HOST_LINE_PATTERN =
        Pattern.compile("host(?:\\s*=\\s*|\\s+)(.*)", Pattern.CASE_INSENSITIVE);

    @Nullable private final String mUser;
    @NonNull private final String mHost;
    @Nullable private final Integer mPort;

    private SshDestination(@Nullable String user, @NonNull String host, @Nullable Integer port) {
        mUser = user;
        mHost = host;
        mPort = port;
    }

    /** Returns the destination for {@code input}, or {@code null} if it is not valid. */
    @Nullable
    public static SshDestination parse(@Nullable String input) {
        if (input == null) return null;

        String destination = input.trim();
        if (destination.length() > MAX_LENGTH) return null;

        Matcher matcher = DESTINATION_PATTERN.matcher(destination);
        if (!matcher.matches()) return null;

        Integer port = null;
        if (matcher.group(4) != null) {
            port = Integer.parseInt(matcher.group(4));
            if (port < 1 || port > 65535) return null;
        }

        String host = matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
        return new SshDestination(matcher.group(1), host, port);
    }

    /** Get the user, or {@code null} if ssh chooses it. */
    @Nullable
    public String getUser() {
        return mUser;
    }

    @NonNull
    public String getHost() {
        return mHost;
    }

    /** Get the port, or {@code null} if ssh chooses it. */
    @Nullable
    public Integer getPort() {
        return mPort;
    }

    /** Get the arguments for the ssh executable. */
    @NonNull
    public String[] toArguments() {
        List<String> arguments = new ArrayList<>();
        if (mPort != null) {
            arguments.add("-p");
            arguments.add(String.valueOf(mPort));
        }
        // End of options, so that the destination can never be read as an option.
        arguments.add("--");
        arguments.add(mUser == null ? mHost : mUser + "@" + mHost);
        return arguments.toArray(new String[0]);
    }

    /** Get the destination in the format accepted by {@link #parse(String)}. */
    @NonNull
    @Override
    public String toString() {
        return (mUser == null ? "" : mUser + "@") +
            (mHost.contains(":") ? "[" + mHost + "]" : mHost) +
            (mPort == null ? "" : ":" + mPort);
    }

    /**
     * Get the literal host aliases declared by {@code Host} lines of a ssh config file. Patterns and aliases
     * that {@link #parse(String)} would not accept are skipped. {@code Include} is not followed.
     */
    @NonNull
    public static List<String> readConfigHosts(@NonNull Reader config) throws IOException {
        LinkedHashSet<String> hosts = new LinkedHashSet<>();
        BufferedReader reader = new BufferedReader(config);
        String line;
        while ((line = reader.readLine()) != null) {
            Matcher matcher = CONFIG_HOST_LINE_PATTERN.matcher(line.trim());
            if (!matcher.matches()) continue;

            for (String host : matcher.group(1).split("\\s+")) {
                if (host.startsWith("#")) break;
                if (host.length() > 2 && host.startsWith("\"") && host.endsWith("\""))
                    host = host.substring(1, host.length() - 1);
                if (host.length() <= MAX_LENGTH && HOST_PATTERN.matcher(host).matches())
                    hosts.add(host);
            }
        }
        return new ArrayList<>(hosts);
    }

}
