package com.termux.app.terminal;

import android.content.Context;
import android.view.ContextThemeWrapper;

import com.termux.R;
import com.termux.app.theme.OmaTermTheme;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.theme.ThemeUtils;
import com.termux.terminal.TerminalColorScheme;
import com.termux.terminal.TextStyle;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
public class EverforestColorsTest {

    private static final int BACKGROUND = 0xff2d353b;
    private static final int FOREGROUND = 0xffd3c6aa;

    private static final int[] ANSI_COLORS = {
        0xff2d353b, 0xffe67e80, 0xffa7c080, 0xffdbbc7f, 0xff7fbbb3, 0xffd699b6, 0xff83c092, 0xffd3c6aa,
        0xff475258, 0xffe67e80, 0xffa7c080, 0xffdbbc7f, 0xff7fbbb3, 0xffd699b6, 0xff83c092, 0xffd3c6aa
    };

    @Rule
    public final TemporaryFolder mTemporaryFolder = new TemporaryFolder();

    private int[] loadColors(File colorsFile) throws IOException {
        TerminalColorScheme scheme = new TerminalColorScheme();
        scheme.updateWith(TerminalPalette.loadProperties(
            RuntimeEnvironment.getApplication(), OmaTermTheme.EVERFOREST, colorsFile));
        return scheme.mDefaultColors;
    }

    private int[] loadColorsWithUserFile(String content) throws IOException {
        File colorsFile = mTemporaryFolder.newFile("colors.properties");
        try (OutputStream out = new FileOutputStream(colorsFile)) {
            out.write(content.getBytes(StandardCharsets.ISO_8859_1));
        }
        return loadColors(colorsFile);
    }

    private void assertColor(int expected, int actual) {
        Assert.assertEquals(Integer.toHexString(expected), Integer.toHexString(actual));
    }

    @Test
    public void testDefaultsWithoutUserFile() throws IOException {
        int[] colors = loadColors(new File(mTemporaryFolder.getRoot(), "missing"));

        for (int i = 0; i < ANSI_COLORS.length; i++)
            assertColor(ANSI_COLORS[i], colors[i]);
        assertColor(BACKGROUND, colors[TextStyle.COLOR_INDEX_BACKGROUND]);
        assertColor(FOREGROUND, colors[TextStyle.COLOR_INDEX_FOREGROUND]);
        assertColor(FOREGROUND, colors[TextStyle.COLOR_INDEX_CURSOR]);

        // The rest of the 256 color palette is not themed.
        int[] upstreamColors = new TerminalColorScheme().mDefaultColors;
        for (int i = ANSI_COLORS.length; i < 256; i++)
            assertColor(upstreamColors[i], colors[i]);
    }

    @Test
    public void testUserColorsOverrideDefaults() throws IOException {
        int[] colors = loadColorsWithUserFile(
            "background=#010203\nforeground=#040506\ncursor=#070809\ncolor1=#0a0b0c\ncolor200=#0d0e0f\n");

        assertColor(0xff010203, colors[TextStyle.COLOR_INDEX_BACKGROUND]);
        assertColor(0xff040506, colors[TextStyle.COLOR_INDEX_FOREGROUND]);
        assertColor(0xff070809, colors[TextStyle.COLOR_INDEX_CURSOR]);
        assertColor(0xff0a0b0c, colors[1]);
        assertColor(0xff0d0e0f, colors[200]);
        assertColor(ANSI_COLORS[2], colors[2]);
    }

    @Test
    public void testCursorContrastsWithUserBackground() throws IOException {
        int[] colors = loadColorsWithUserFile("background=#ffffff\n");

        assertColor(0xff000000, colors[TextStyle.COLOR_INDEX_CURSOR]);
    }

    @Test
    public void testDefaultCursorKeptWithoutUserBackground() throws IOException {
        int[] colors = loadColorsWithUserFile("color1=#0a0b0c\n");

        assertColor(FOREGROUND, colors[TextStyle.COLOR_INDEX_CURSOR]);
    }

    @Test
    @Config(qualifiers = "notnight")
    public void testToolbarColorsInLightMode() {
        assertToolbarColors();
    }

    @Test
    @Config(qualifiers = "night")
    public void testToolbarColorsInNightMode() {
        assertToolbarColors();
    }

    private void assertToolbarColors() {
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
            R.style.Theme_TermuxActivity_DayNight_NoActionBar);

        assertColor(FOREGROUND, ThemeUtils.getSystemAttrColor(context, ExtraKeysView.ATTR_BUTTON_TEXT_COLOR, 0));
        assertColor(0xff7fbbb3, ThemeUtils.getSystemAttrColor(context, ExtraKeysView.ATTR_BUTTON_ACTIVE_TEXT_COLOR, 0));
        assertColor(BACKGROUND, ThemeUtils.getSystemAttrColor(context, ExtraKeysView.ATTR_BUTTON_BACKGROUND_COLOR, 0));
        assertColor(0xff3d484d, ThemeUtils.getSystemAttrColor(context, ExtraKeysView.ATTR_BUTTON_ACTIVE_BACKGROUND_COLOR, 0));
    }

}
