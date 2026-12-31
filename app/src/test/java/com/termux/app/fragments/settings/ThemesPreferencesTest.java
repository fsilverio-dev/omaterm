package com.termux.app.fragments.settings;

import android.content.Context;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RadioButton;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceViewHolder;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;
import com.termux.app.theme.ThemePreview;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** Checks the theme cards, their previews, and that a theme is only applied after confirming it. */
@RunWith(RobolectricTestRunner.class)
public class ThemesPreferencesTest {

    private final Context mContext = RuntimeEnvironment.getApplication();

    private SettingsActivity openThemes() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        find(activity, "themes").performClick();
        ShadowLooper.idleMainLooper();
        return activity;
    }

    private static Preference find(SettingsActivity activity, String key) {
        PreferenceFragmentCompat page = (PreferenceFragmentCompat) activity.getSupportFragmentManager()
            .findFragmentById(R.id.settings);
        Assert.assertNotNull(page);
        Preference preference = page.findPreference(key);
        Assert.assertNotNull(key, preference);
        return preference;
    }

    private static ThemePreference findCard(SettingsActivity activity, OmaTermTheme theme) {
        return (ThemePreference) find(activity, "theme_" + theme.getId());
    }

    private static ThemePreviewDialogFragment getPreview(SettingsActivity activity) {
        return (ThemePreviewDialogFragment) activity.getSupportFragmentManager()
            .findFragmentByTag(ThemePreviewDialogFragment.TAG);
    }

    private static AlertDialog openPreview(SettingsActivity activity, OmaTermTheme theme) {
        findCard(activity, theme).performClick();
        ShadowLooper.idleMainLooper();
        ThemePreviewDialogFragment preview = getPreview(activity);
        Assert.assertNotNull(preview);
        return (AlertDialog) preview.requireDialog();
    }

    @Test
    public void testCurrentThemeIsMarked() {
        for (OmaTermTheme selected : OmaTermTheme.values()) {
            ThemeManager.selectTheme(mContext, selected);
            SettingsActivity activity = openThemes();
            for (OmaTermTheme theme : OmaTermTheme.values())
                Assert.assertEquals(theme.getId(), theme == selected, findCard(activity, theme).isCurrent());
            Assert.assertEquals(selected != OmaTermTheme.EVERFOREST,
                find(activity, ThemesPreferencesFragment.KEY_RESET).isEnabled());
            activity.finish();
        }
    }

    @Test
    public void testCardLayout() {
        SettingsActivity activity = openThemes();
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ThemePreference card = findCard(activity, theme);
            View view = LayoutInflater.from(activity).inflate(card.getLayoutResource(), new FrameLayout(activity), false);
            card.onBindViewHolder(PreferenceViewHolder.createInstanceForTests(view));

            boolean isCurrent = theme == OmaTermTheme.EVERFOREST;
            Assert.assertEquals(isCurrent, ((RadioButton) view.findViewById(R.id.theme_radio)).isChecked());
            Assert.assertEquals(isCurrent ? View.VISIBLE : View.GONE, view.findViewById(R.id.theme_current).getVisibility());
            Assert.assertEquals(activity.getString(theme.getTitle()) + " theme" + (isCurrent ? ", currently used" : ""),
                String.valueOf(view.getContentDescription()));
        }
    }

    @Test
    public void testPreviewHasSwatches() {
        FrameLayout container = new FrameLayout(
            ThemeManager.createThemedContext(mContext, OmaTermTheme.EVERFOREST));
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            ThemePreview.show(container, theme);
            Assert.assertEquals("Must replace the previous one", 1, container.getChildCount());
            Assert.assertEquals(8, ((ViewGroup) container.findViewById(R.id.theme_preview_colors)).getChildCount());
            Assert.assertEquals(8, ((ViewGroup) container.findViewById(R.id.theme_preview_bright_colors)).getChildCount());
        }
    }

    @Test
    public void testCancelKeepsTheme() {
        SettingsActivity activity = openThemes();
        AlertDialog dialog = openPreview(activity, OmaTermTheme.SOLITUDE);
        Assert.assertEquals("Only previewed", OmaTermTheme.EVERFOREST, ThemeManager.getSelectedTheme(mContext));

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();

        Assert.assertEquals(OmaTermTheme.EVERFOREST, ThemeManager.getSelectedTheme(mContext));
        Assert.assertNull(getPreview(activity));
    }

    @Test
    public void testApply() {
        AlertDialog dialog = openPreview(openThemes(), OmaTermTheme.TOKYO_NIGHT);

        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();

        Assert.assertEquals(OmaTermTheme.TOKYO_NIGHT, ThemeManager.getSelectedTheme(mContext));
    }

    @Test
    public void testCurrentThemeCannotBeAppliedAgain() {
        AlertDialog dialog = openPreview(openThemes(), OmaTermTheme.EVERFOREST);
        Assert.assertNotEquals(View.VISIBLE, dialog.getButton(DialogInterface.BUTTON_POSITIVE).getVisibility());
    }

    @Test
    public void testReset() {
        ThemeManager.selectTheme(mContext, OmaTermTheme.ETHEREAL);
        find(openThemes(), ThemesPreferencesFragment.KEY_RESET).performClick();
        ShadowLooper.idleMainLooper();

        Assert.assertEquals(OmaTermTheme.EVERFOREST, ThemeManager.getSelectedTheme(mContext));
    }

}
