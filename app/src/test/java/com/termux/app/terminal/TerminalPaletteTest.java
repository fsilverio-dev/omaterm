package com.termux.app.terminal;

import android.content.Context;

import com.termux.app.terminal.LauncherSettings.LaunchMode;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.termux.terminal.TermuxTerminalSessionClientBase;
import com.termux.terminal.TerminalColorScheme;
import com.termux.terminal.TerminalColors;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TextStyle;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/** Checks the terminal colors of each theme, and that changing them updates the running sessions and nothing else. */
@RunWith(RobolectricTestRunner.class)
public class TerminalPaletteTest {

    private static final int PID = 1234;

    @Rule
    public final TemporaryFolder mTemporaryFolder = new TemporaryFolder();

    private final Context mContext = RuntimeEnvironment.getApplication();

    /** The scheme is static, so other tests may have changed it. */
    @Before
    @After
    public void resetState() {
        TerminalColors.COLOR_SCHEME.updateWith(new Properties());
        TermuxShellManager.getShellManager().mTermuxSessions.clear();
    }

    /**
     * The ANSI colors, followed by the foreground, background and cursor. They are the values of the colors.toml
     * files of omarchy 4.6.3-1, in the order of its alacritty.toml.tpl.
     */
    private static int[] getExpectedColors(OmaTermTheme theme) {
        switch (theme) {
            case EVERFOREST:
                return new int[]{
                    0xff2d353b, 0xffe67e80, 0xffa7c080, 0xffdbbc7f, 0xff7fbbb3, 0xffd699b6, 0xff83c092, 0xffd3c6aa,
                    0xff475258, 0xffe67e80, 0xffa7c080, 0xffdbbc7f, 0xff7fbbb3, 0xffd699b6, 0xff83c092, 0xffd3c6aa,
                    0xffd3c6aa, 0xff2d353b, 0xffd3c6aa};
            case SOLITUDE:
                return new int[]{
                    0xff101315, 0xff565d60, 0xff9fa5a9, 0xffd9dbdc, 0xff798186, 0xffaeaeae, 0xff707070, 0xffcacccc,
                    0xff4b4e55, 0xffde6145, 0xff343d41, 0xffc9c2b4, 0xff5d6367, 0xff9a9a9a, 0xff707070, 0xffa5aeb4,
                    0xffcacccc, 0xff101315, 0xffa5aeb4};
            case ETHEREAL:
                return new int[]{
                    0xff060b1e, 0xffed5b5a, 0xff92a593, 0xffe9bb4f, 0xff7d82d9, 0xffc89dc1, 0xffa3bfd1, 0xffffcead,
                    0xff6d7db6, 0xfffaaaa9, 0xffc4cfc4, 0xfff7dc9c, 0xffc2c4f0, 0xffead7e7, 0xffdfeaf0, 0xffffcead,
                    0xffffcead, 0xff060b1e, 0xffffcead};
            case TOKYO_NIGHT:
                return new int[]{
                    0xff1a1b26, 0xfff7768e, 0xff9ece6a, 0xffe0af68, 0xff7aa2f7, 0xffad8ee6, 0xff449dab, 0xffa9b1d6,
                    0xff414868, 0xffff7a93, 0xffb9f27c, 0xffff9e64, 0xff7da6ff, 0xffbb9af7, 0xff0db9d7, 0xffc0caf5,
                    0xffa9b1d6, 0xff1a1b26, 0xffc0caf5};
            default:
                throw new AssertionError("No expected colors for " + theme);
        }
    }

    private static void assertColor(String message, int expected, int actual) {
        Assert.assertEquals(message, Integer.toHexString(expected), Integer.toHexString(actual));
    }

    private static void assertThemeColors(OmaTermTheme theme, int[] colors) {
        int[] expected = getExpectedColors(theme);
        for (int i = 0; i < 16; i++) assertColor(theme + " color" + i, expected[i], colors[i]);
        assertColor(theme + " foreground", expected[16], colors[TextStyle.COLOR_INDEX_FOREGROUND]);
        assertColor(theme + " background", expected[17], colors[TextStyle.COLOR_INDEX_BACKGROUND]);
        assertColor(theme + " cursor", expected[18], colors[TextStyle.COLOR_INDEX_CURSOR]);
    }

    private File getMissingFile() {
        return new File(mTemporaryFolder.getRoot(), "missing");
    }

    private File createUserFile(String content) throws Exception {
        File file = mTemporaryFolder.newFile();
        Files.write(file.toPath(), content.getBytes(StandardCharsets.ISO_8859_1));
        return file;
    }

    /** Create a session with an emulator, but without starting a process, which needs the native library. */
    private static TermuxSession createSession() throws Exception {
        TermuxTerminalSessionClientBase client = new TermuxTerminalSessionClientBase();
        TerminalSession session = new TerminalSession("/bin/sh", "/", new String[0], new String[0], 100, client);
        setField(session, "mEmulator", new TerminalEmulator(session, 20, 5, 10, 20, 100, client));
        setField(session, "mShellPid", PID);

        Constructor<?> constructor = TermuxSession.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        return (TermuxSession) constructor.newInstance(session, new ExecutionCommand(0), null, false);
    }

    private static void setField(TerminalSession session, String name, Object value) throws Exception {
        Field field = TerminalSession.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(session, value);
    }

    private static int[] getColors(TermuxSession session) {
        return session.getTerminalSession().getEmulator().mColors.mCurrentColors;
    }

    @Test
    public void testThemeColors() {
        int[] upstreamColors = new TerminalColorScheme().mDefaultColors;
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            int[] colors = TerminalPalette.getThemeColors(mContext, theme);
            assertThemeColors(theme, colors);
            // The rest of the 256 color palette is not themed.
            for (int i = 16; i < 256; i++) assertColor("color" + i, upstreamColors[i], colors[i]);
        }
    }

    @Test
    public void testUserColorsHavePrecedencePerKey() throws Exception {
        String content = "color1=#0a0b0c\nforeground=#010203\n";
        File file = createUserFile(content);

        for (OmaTermTheme theme : OmaTermTheme.values()) {
            TerminalPalette.apply(mContext, theme, file, Collections.emptyList());

            int[] colors = TerminalColors.COLOR_SCHEME.mDefaultColors.clone();
            assertColor(theme + " color1", 0xff0a0b0c, colors[1]);
            assertColor(theme + " foreground", 0xff010203, colors[TextStyle.COLOR_INDEX_FOREGROUND]);

            // All others are still those of the theme.
            colors[1] = getExpectedColors(theme)[1];
            colors[TextStyle.COLOR_INDEX_FOREGROUND] = getExpectedColors(theme)[16];
            assertThemeColors(theme, colors);
        }

        Assert.assertEquals(content, new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1));
    }

    @Test
    public void testInvalidUserFileDoesNotBreakTheme() throws Exception {
        for (String content : new String[]{"color1=red\n", "unknown=#ffffff\n", "color9999=#ffffff\n", "color1=\\u00zz\n"}) {
            TerminalPalette.apply(mContext, OmaTermTheme.ETHEREAL, createUserFile(content), Collections.emptyList());
            assertThemeColors(OmaTermTheme.ETHEREAL, TerminalColors.COLOR_SCHEME.mDefaultColors);
        }
    }

    @Test
    public void testAllSessionsAreUpdated() throws Exception {
        List<TermuxSession> sessions = Arrays.asList(createSession(), createSession(), createSession());

        for (OmaTermTheme theme : OmaTermTheme.values()) {
            TerminalPalette.apply(mContext, theme, getMissingFile(), sessions);
            for (TermuxSession session : sessions) assertThemeColors(theme, getColors(session));
        }
    }

    @Test
    public void testSessionWithoutEmulatorIsIgnored() throws Exception {
        TermuxSession session = createSession();
        setField(session.getTerminalSession(), "mEmulator", null);

        TerminalPalette.apply(mContext, OmaTermTheme.SOLITUDE, getMissingFile(), Collections.singletonList(session));

        Assert.assertNull(session.getTerminalSession().getEmulator());
    }

    /** The colors are also loaded when a session is added, which must not reset those set by programs in others. */
    @Test
    public void testColorsSetByProgramsAreKeptIfThemeIsUnchanged() throws Exception {
        List<TermuxSession> sessions = Collections.singletonList(createSession());
        TerminalPalette.apply(mContext, OmaTermTheme.SOLITUDE, getMissingFile(), sessions);
        getColors(sessions.get(0))[1] = 0xff123456;

        TerminalPalette.apply(mContext, OmaTermTheme.SOLITUDE, getMissingFile(), sessions);
        assertColor("unchanged", 0xff123456, getColors(sessions.get(0))[1]);

        TerminalPalette.apply(mContext, OmaTermTheme.ETHEREAL, getMissingFile(), sessions);
        assertThemeColors(OmaTermTheme.ETHEREAL, getColors(sessions.get(0)));
    }

    @Test
    public void testSelectingThemeKeepsSessionsAndLauncherSettings() throws Exception {
        List<TermuxSession> sessions = TermuxShellManager.getShellManager().mTermuxSessions;
        for (int i = 0; i < 3; i++) sessions.add(createSession());
        List<TermuxSession> oldSessions = new ArrayList<>(sessions);
        List<TerminalEmulator> oldEmulators = new ArrayList<>();
        for (TermuxSession session : sessions) {
            session.getTerminalSession().getEmulator().append("output".getBytes(StandardCharsets.UTF_8), 6);
            oldEmulators.add(session.getTerminalSession().getEmulator());
        }

        LauncherSettings settings = new LauncherSettings(mContext);
        SshDestination host = SshDestination.parse("me@laptop");
        Assert.assertNotNull(host);
        settings.setLaunchMode(LaunchMode.CLOUD);
        settings.setRemoteHost(host);
        settings.addSavedHost(host);
        settings.setDefaultSshHost(host);

        ThemeManager.selectTheme(mContext, OmaTermTheme.TOKYO_NIGHT);

        Assert.assertEquals(oldSessions, sessions);
        for (int i = 0; i < sessions.size(); i++) {
            TerminalSession session = sessions.get(i).getTerminalSession();
            Assert.assertSame(oldEmulators.get(i), session.getEmulator());
            Assert.assertEquals(PID, session.getPid());
            Assert.assertTrue(session.isRunning());
            Assert.assertEquals("output", session.getEmulator().getScreen().getTranscriptText().trim());
            assertThemeColors(OmaTermTheme.TOKYO_NIGHT, getColors(sessions.get(i)));
        }

        Assert.assertEquals(LaunchMode.CLOUD, settings.getLaunchMode());
        Assert.assertEquals(host.toString(), String.valueOf(settings.getRemoteHost()));
        Assert.assertEquals(host.toString(), String.valueOf(settings.getDefaultSshHost()));
        Assert.assertEquals(Collections.singletonList(host.toString()), settings.getSavedHosts());
    }

}
