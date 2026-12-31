package com.termux.app.theme;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.models.ReportInfo;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.theme.ThemeUtils;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Checks the theme registry, the stored selection, and that activities use the selected theme. */
@RunWith(RobolectricTestRunner.class)
public class OmaTermThemeTest {

    private static final int[] ATTRS = {
        R.attr.omatermColorBackground, R.attr.omatermColorDrawer, R.attr.omatermColorSurface,
        R.attr.omatermColorSelected, R.attr.omatermColorBorder, R.attr.omatermColorAction,
        R.attr.omatermColorFocus, R.attr.omatermColorError, R.attr.omatermColorRipple,
        R.attr.omatermColorTextHighlight, R.attr.omatermTextColorPrimary, R.attr.omatermTextColorSecondary,
        R.attr.omatermTextColorAction
    };

    private final Context mContext = RuntimeEnvironment.getApplication();

    /** The colors for {@link #ATTRS}, from the colors.toml files of omarchy 4.6.3-1. */
    private static int[] getExpectedColors(OmaTermTheme theme) {
        switch (theme) {
            case EVERFOREST:
                return new int[]{0xff2d353b, 0xff21272c, 0xff343f44, 0xff3d484d, 0xff475258, 0xffa7c080, 0xff7fbbb3,
                    0xffe67e80, 0x33d3c6aa, 0x407fbbb3, 0xffd3c6aa, 0xff9da9a0, 0xffa7c080};
            case SOLITUDE:
                return new int[]{0xff101315, 0xff0c0e10, 0xff101315, 0xff343d41, 0xff4b4e55, 0xff9fa5a9, 0xff798186,
                    0xffde6145, 0x33cacccc, 0x40798186, 0xffcacccc, 0xffcbc2be, 0xff9fa5a9};
            case ETHEREAL:
                return new int[]{0xff060b1e, 0xff040816, 0xff131a3a, 0xff252e56, 0xff6d7db6, 0xff92a593, 0xff7d82d9,
                    0xffed5b5a, 0x33ffcead, 0x407d82d9, 0xffffcead, 0xffc9b8a6, 0xff92a593};
            case TOKYO_NIGHT:
                return new int[]{0xff1a1b26, 0xff13141c, 0xff24283b, 0xff292e42, 0xff414868, 0xff9ece6a, 0xff7aa2f7,
                    0xfff7768e, 0x33c0caf5, 0x407aa2f7, 0xffc0caf5, 0xffa9b1d6, 0xff9ece6a};
            default:
                throw new AssertionError("No expected colors for " + theme);
        }
    }

    private static int getExpectedColor(OmaTermTheme theme, int attr) {
        for (int i = 0; i < ATTRS.length; i++)
            if (ATTRS[i] == attr) return getExpectedColors(theme)[i];
        throw new AssertionError("Unknown attribute");
    }

    private static void assertColor(String message, int expected, int actual) {
        Assert.assertEquals(message, Integer.toHexString(expected), Integer.toHexString(actual));
    }

    private static void assertAttr(OmaTermTheme theme, int omatermAttr, Context context, int attr) {
        assertColor(theme + " " + context.getResources().getResourceName(attr),
            getExpectedColor(theme, omatermAttr), ThemeUtils.getSystemAttrColor(context, attr, 0));
    }

    /** Applies the theme like {@link ThemeManager} does for an activity with the manifest theme {@code style}. */
    private Context themed(int style, OmaTermTheme theme) {
        Context context = new ContextThemeWrapper(mContext, style);
        if (theme.getOverlay() != 0) context.getTheme().applyStyle(theme.getOverlay(), true);
        return context;
    }

    @Test
    public void testRegistry() {
        List<String> ids = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ids.add(theme.getId());
            titles.add(mContext.getString(theme.getTitle()));
            Assert.assertSame(theme, OmaTermTheme.of(theme.getId()));
        }
        Assert.assertEquals(Arrays.asList("everforest", "solitude", "ethereal", "tokyo-night"), ids);
        Assert.assertEquals(Arrays.asList("Everforest", "Solitude", "Ethereal", "Tokyo Night"), titles);
    }

    @Test
    public void testUnknownIdsFallBackToEverforest() {
        Assert.assertSame(OmaTermTheme.EVERFOREST, ThemeManager.getSelectedTheme(mContext));
        for (String id : new String[]{null, "", "gruvbox", "EVERFOREST"})
            Assert.assertSame(id, OmaTermTheme.EVERFOREST, OmaTermTheme.of(id));

        mContext.getSharedPreferences(ThemeManager.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putString(ThemeManager.KEY_THEME, "removed-theme").commit();
        Assert.assertSame(OmaTermTheme.EVERFOREST, ThemeManager.getSelectedTheme(mContext));
    }

    @Test
    public void testSelectionIsStored() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ThemeManager.selectTheme(mContext, theme);
            Assert.assertSame(theme, ThemeManager.getSelectedTheme(mContext));
            Assert.assertEquals(theme.getId(), mContext.getSharedPreferences(ThemeManager.PREFERENCES_NAME,
                Context.MODE_PRIVATE).getString(ThemeManager.KEY_THEME, null));
        }
    }

    @Test
    public void testSemanticColors() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            Context context = themed(R.style.Theme_TermuxActivity_DayNight_NoActionBar, theme);
            for (int attr : ATTRS) assertAttr(theme, attr, context, attr);
        }
    }

    /** The colors must also reach the native attributes, which most views use. */
    @Test
    public void testActivityThemes() throws Exception {
        ActivityInfo[] activities = mContext.getPackageManager()
            .getPackageInfo(mContext.getPackageName(), PackageManager.GET_ACTIVITIES).activities;

        for (OmaTermTheme theme : OmaTermTheme.values()) {
            for (ActivityInfo activity : activities) {
                if (!activity.name.startsWith("com.termux.")) continue;
                Context context = themed(activity.getThemeResource(), theme);
                assertAttr(theme, R.attr.omatermColorBackground, context, android.R.attr.windowBackground);
                assertAttr(theme, R.attr.omatermColorBackground, context, android.R.attr.statusBarColor);
                assertAttr(theme, R.attr.omatermColorBackground, context, android.R.attr.navigationBarColor);
                assertAttr(theme, R.attr.omatermTextColorPrimary, context, android.R.attr.textColorPrimary);
                assertAttr(theme, R.attr.omatermTextColorSecondary, context, android.R.attr.textColorSecondary);
                assertAttr(theme, R.attr.omatermColorFocus, context, android.R.attr.textColorLink);
            }
        }
    }

    @Test
    public void testTerminalSurfaces() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            Context context = themed(R.style.Theme_TermuxActivity_DayNight_NoActionBar, theme);

            assertAttr(theme, R.attr.omatermColorDrawer, context, R.attr.termuxActivityDrawerBackground);
            assertAttr(theme, R.attr.omatermColorAction, context, R.attr.termuxActivityDrawerImageTint);
            assertAttr(theme, R.attr.omatermTextColorPrimary, context, ExtraKeysView.ATTR_BUTTON_TEXT_COLOR);
            assertAttr(theme, R.attr.omatermColorFocus, context, ExtraKeysView.ATTR_BUTTON_ACTIVE_TEXT_COLOR);
            assertAttr(theme, R.attr.omatermColorBackground, context, ExtraKeysView.ATTR_BUTTON_BACKGROUND_COLOR);
            assertAttr(theme, R.attr.omatermColorSelected, context, ExtraKeysView.ATTR_BUTTON_ACTIVE_BACKGROUND_COLOR);

            View bar = LayoutInflater.from(context).inflate(R.layout.view_shortcut_bar, new FrameLayout(context), false);
            TextView item = bar.findViewById(R.id.shortcut_watts);
            assertColor(theme + " shortcut", getExpectedColor(theme, R.attr.omatermTextColorPrimary),
                item.getCurrentTextColor());

            Context dialog = new AlertDialog.Builder(context).getContext();
            assertAttr(theme, R.attr.omatermColorSurface, dialog, android.R.attr.colorBackground);
            assertAttr(theme, R.attr.omatermTextColorPrimary, dialog, android.R.attr.textColorPrimary);

            EditText input = new EditText(context);
            assertColor(theme + " highlight", getExpectedColor(theme, R.attr.omatermColorTextHighlight),
                input.getHighlightColor());
        }
    }

    @Test
    public void testReportCodeBlock() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            Context context = themed(R.style.Theme_TermuxApp_DayNight_NoActionBar, theme);
            View view = LayoutInflater.from(context).inflate(
                com.termux.shared.R.layout.markdown_adapter_node_code_block, new FrameLayout(context), false);
            GradientDrawable background = (GradientDrawable) view.findViewById(com.termux.shared.R.id.code_text_view)
                .getBackground();
            Assert.assertNotNull(background.getColor());
            assertColor(theme + " code block", getExpectedColor(theme, R.attr.omatermColorSurface),
                background.getColor().getDefaultColor());
        }
    }

    private static double getLuminance(int color) {
        double[] parts = {Color.red(color) / 255d, Color.green(color) / 255d, Color.blue(color) / 255d};
        for (int i = 0; i < parts.length; i++)
            parts[i] = parts[i] <= 0.03928 ? parts[i] / 12.92 : Math.pow((parts[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * parts[0] + 0.7152 * parts[1] + 0.0722 * parts[2];
    }

    private static double getContrast(int color1, int color2) {
        double luminance1 = getLuminance(color1);
        double luminance2 = getLuminance(color2);
        return (Math.max(luminance1, luminance2) + 0.05) / (Math.min(luminance1, luminance2) + 0.05);
    }

    @Test
    public void testTextIsReadable() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            for (int text : new int[]{R.attr.omatermTextColorPrimary, R.attr.omatermTextColorSecondary, R.attr.omatermTextColorAction}) {
                String message = theme + " " + mContext.getResources().getResourceName(text);
                Assert.assertTrue(message, getContrast(getExpectedColor(theme, text),
                    getExpectedColor(theme, R.attr.omatermColorBackground)) >= 4.5);
                // Everforest has 4.4 for secondary text.
                Assert.assertTrue(message + " on surface", getContrast(getExpectedColor(theme, text),
                    getExpectedColor(theme, R.attr.omatermColorSurface)) >= 4.4);
            }
        }
    }

    /** A preview must show its own theme, whichever one is selected. */
    @Test
    public void testThemedContextIgnoresSelectedTheme() {
        for (OmaTermTheme selected : OmaTermTheme.values()) {
            Context base = themed(R.style.Theme_TermuxApp_DayNight_NoActionBar, selected);
            for (OmaTermTheme theme : OmaTermTheme.values()) {
                Context context = ThemeManager.createThemedContext(base, theme);
                for (int attr : ATTRS) assertAttr(theme, attr, context, attr);
            }
            assertAttr(selected, R.attr.omatermColorBackground, base, R.attr.omatermColorBackground);
        }
    }

    @Test
    public void testNotificationColor() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ThemeManager.selectTheme(mContext, theme);
            assertColor(theme.getId(), getExpectedColor(theme, R.attr.omatermColorAction),
                ThemeManager.getSelectedThemeColor(mContext, R.attr.omatermColorAction));
        }
    }

    /** The system bars are only read when the views are created, so this also checks that it is applied before. */
    @Test
    public void testActivitiesUseSelectedTheme() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ThemeManager.selectTheme(mContext, theme);
            int background = getExpectedColor(theme, R.attr.omatermColorBackground);

            ActivityController<SettingsActivity> settings = Robolectric.buildActivity(SettingsActivity.class).setup();
            assertColor(theme + " settings", background, settings.get().getWindow().getStatusBarColor());
            assertColor(theme + " settings", background, settings.get().getWindow().getNavigationBarColor());
            assertAttr(theme, R.attr.omatermColorAction, settings.get(), R.attr.omatermColorAction);
            settings.pause().stop().destroy();

            // From termux-shared, which does not know the themes.
            ReportInfo reportInfo = new ReportInfo("test", "test", "test");
            reportInfo.setReportString("test");
            ActivityController<ReportActivity> report = Robolectric.buildActivity(ReportActivity.class,
                ReportActivity.newInstance(mContext, reportInfo).contentIntent).setup();
            assertColor(theme + " report", background, report.get().getWindow().getStatusBarColor());
            assertAttr(theme, R.attr.omatermColorAction, report.get(), R.attr.omatermColorAction);
            report.pause().stop().destroy();
        }
    }

    /** Counts the calls instead of being recreated. */
    public static class TestActivity extends Activity {
        int mRecreateCalls;

        @Override
        public void recreate() {
            mRecreateCalls++;
        }
    }

    @Test
    public void testVisibleActivityIsRecreated() {
        TestActivity activity = Robolectric.buildActivity(TestActivity.class).setup().get();
        Assert.assertEquals(0, activity.mRecreateCalls);

        ThemeManager.selectTheme(mContext, OmaTermTheme.EVERFOREST);
        Assert.assertEquals("Already used", 0, activity.mRecreateCalls);

        ThemeManager.selectTheme(mContext, OmaTermTheme.SOLITUDE);
        Assert.assertEquals(1, activity.mRecreateCalls);
    }

    /** Like the terminal when returning from the settings. */
    @Test
    public void testStoppedActivityIsRecreatedWhenStarted() {
        ActivityController<TestActivity> controller = Robolectric.buildActivity(TestActivity.class).setup();
        TestActivity activity = controller.get();

        controller.pause().stop();
        ThemeManager.selectTheme(mContext, OmaTermTheme.TOKYO_NIGHT);
        Assert.assertEquals(0, activity.mRecreateCalls);
        controller.restart();
        Assert.assertEquals(1, activity.mRecreateCalls);

        // Nothing to do if the theme was changed back in the meantime.
        controller.stop();
        ThemeManager.selectTheme(mContext, OmaTermTheme.EVERFOREST);
        controller.restart();
        Assert.assertEquals(1, activity.mRecreateCalls);
    }

}
