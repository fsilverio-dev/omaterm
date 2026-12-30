package com.termux.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.termux.R;
import com.termux.shared.theme.ThemeUtils;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Checks that all app surfaces use the Everforest colors, both in the light and dark system modes. */
@RunWith(RobolectricTestRunner.class)
public class EverforestThemeTest {

    private static final int BACKGROUND = 0xff2d353b;
    private static final int DRAWER = 0xff21272c;
    private static final int SURFACE = 0xff343f44;
    private static final int SELECTED = 0xff3d484d;
    private static final int TEXT_PRIMARY = 0xffd3c6aa;
    private static final int TEXT_SECONDARY = 0xff9da9a0;
    private static final int ACTION = 0xffa7c080;
    private static final int FOCUS = 0xff7fbbb3;
    private static final int ERROR = 0xffe67e80;

    private Context themed(int theme) {
        return new ContextThemeWrapper(RuntimeEnvironment.getApplication(), theme);
    }

    private Context terminalContext() {
        return themed(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
    }

    private void assertColor(String message, int expected, int actual) {
        Assert.assertEquals(message, Integer.toHexString(expected), Integer.toHexString(actual));
    }

    private void assertAttr(String message, int expected, Context context, int attr) {
        assertColor(message, expected, ThemeUtils.getSystemAttrColor(context, attr, 0));
    }

    private void assertShapeColor(String message, int expected, Drawable drawable) {
        ColorStateList color = ((GradientDrawable) drawable).getColor();
        Assert.assertNotNull(message, color);
        assertColor(message, expected, color.getDefaultColor());
    }

    private void assertTextAndControls(String message, Context context) {
        assertAttr(message, TEXT_PRIMARY, context, android.R.attr.textColorPrimary);
        assertAttr(message, TEXT_SECONDARY, context, android.R.attr.textColorSecondary);
        assertAttr(message, TEXT_SECONDARY, context, android.R.attr.textColorHint);
        assertAttr(message, FOCUS, context, android.R.attr.textColorLink);
        assertAttr(message, ACTION, context, android.R.attr.colorAccent);
        assertAttr(message, FOCUS, context, android.R.attr.colorControlActivated);
    }

    @Test
    @Config(qualifiers = "notnight")
    public void testActivityThemesInLightMode() throws Exception {
        assertActivityThemes();
    }

    @Test
    @Config(qualifiers = "night")
    public void testActivityThemesInNightMode() throws Exception {
        assertActivityThemes();
    }

    private void assertActivityThemes() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        ActivityInfo[] activities = app.getPackageManager()
            .getPackageInfo(app.getPackageName(), PackageManager.GET_ACTIVITIES).activities;

        int checked = 0;
        for (ActivityInfo activity : activities) {
            if (!activity.name.startsWith("com.termux.")) continue;
            Context context = themed(activity.getThemeResource());
            assertAttr(activity.name, BACKGROUND, context, android.R.attr.windowBackground);
            assertAttr(activity.name, BACKGROUND, context, android.R.attr.colorBackground);
            assertAttr(activity.name, BACKGROUND, context, android.R.attr.statusBarColor);
            assertTextAndControls(activity.name, context);
            checked++;
        }
        Assert.assertTrue(checked > 0);
    }

    @Test
    @Config(qualifiers = "notnight")
    public void testDialogsInLightMode() {
        assertDialogs();
    }

    @Test
    @Config(qualifiers = "night")
    public void testDialogsInNightMode() {
        assertDialogs();
    }

    private void assertDialogs() {
        // Used for WATTS, SSH, rename, message and terminal menu dialogs.
        Context framework = new AlertDialog.Builder(terminalContext()).getContext();
        assertAttr("framework", SURFACE, framework, android.R.attr.colorBackground);
        assertAttr("framework", TEXT_PRIMARY, framework, android.R.attr.textColorAlertDialogListItem);
        assertTextAndControls("framework", framework);
        assertColor("framework button", ACTION,
            new Button(framework, null, android.R.attr.buttonBarButtonStyle).getCurrentTextColor());

        // Used for preference dialogs.
        Context appCompat = new androidx.appcompat.app.AlertDialog.Builder(
            themed(R.style.Theme_TermuxApp_DayNight_NoActionBar)).getContext();
        assertAttr("appcompat", SURFACE, appCompat, android.R.attr.colorBackground);
        assertTextAndControls("appcompat", appCompat);
    }

    private void assertDialogButton(String message, int expected, Button button) {
        assertColor(message, expected, button.getCurrentTextColor());

        button.setEnabled(false);
        // The secondary text color at 60%.
        assertColor(message + " disabled", 0x999da9a0, button.getCurrentTextColor());
    }

    @Test
    public void testFrameworkDialogButtons() {
        AlertDialog dialog = new AlertDialog.Builder(terminalContext())
            .setMessage("message")
            .setPositiveButton("positive", null)
            .setNegativeButton("negative", null)
            .setNeutralButton("neutral", null)
            .create();
        dialog.create();

        assertDialogButton("positive", ACTION, dialog.getButton(AlertDialog.BUTTON_POSITIVE));
        assertDialogButton("negative", TEXT_PRIMARY, dialog.getButton(AlertDialog.BUTTON_NEGATIVE));
        assertDialogButton("neutral", TEXT_PRIMARY, dialog.getButton(AlertDialog.BUTTON_NEUTRAL));
    }

    @Test
    public void testAppCompatDialogButtons() {
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(
            themed(R.style.Theme_TermuxApp_DayNight_NoActionBar))
            .setMessage("message")
            .setPositiveButton("positive", null)
            .setNegativeButton("negative", null)
            .setNeutralButton("neutral", null)
            .create();
        dialog.create();

        assertDialogButton("positive", ACTION, dialog.getButton(AlertDialog.BUTTON_POSITIVE));
        assertDialogButton("negative", TEXT_PRIMARY, dialog.getButton(AlertDialog.BUTTON_NEGATIVE));
        assertDialogButton("neutral", TEXT_PRIMARY, dialog.getButton(AlertDialog.BUTTON_NEUTRAL));
    }

    @Test
    public void testMessageDialogLayout() {
        Context context = new AlertDialog.Builder(terminalContext()).getContext();
        View view = LayoutInflater.from(context).inflate(com.termux.shared.R.layout.dialog_show_message, null);

        TextView title = view.findViewById(com.termux.shared.R.id.dialog_title);
        TextView message = view.findViewById(com.termux.shared.R.id.dialog_message);
        assertColor("title", TEXT_PRIMARY, title.getCurrentTextColor());
        assertColor("message", TEXT_PRIMARY, message.getCurrentTextColor());
    }

    @Test
    public void testPopupMenuBackground() {
        TypedArray array = terminalContext().obtainStyledAttributes(null,
            new int[]{android.R.attr.popupBackground}, androidx.appcompat.R.attr.popupMenuStyle, 0);
        Drawable background = array.getDrawable(0);
        array.recycle();

        assertShapeColor("popup", SURFACE, background);
    }

    @Test
    public void testTextField() {
        // Created like in TextInputDialogUtils.
        EditText input = new EditText(terminalContext());

        assertColor("text", TEXT_PRIMARY, input.getCurrentTextColor());
        assertColor("hint", TEXT_SECONDARY, input.getCurrentHintTextColor());
        assertColor("highlight", 0x407fbbb3, input.getHighlightColor());
    }

    @Test
    public void testDisabledTextIsDistinguishable() {
        TextView view = new TextView(terminalContext());
        view.setTextColor(terminalContext().getColorStateList(R.color.everforest_text_primary));
        int enabledColor = view.getCurrentTextColor();
        view.setEnabled(false);

        Assert.assertNotEquals(enabledColor, view.getCurrentTextColor());
    }

    @Test
    public void testSessionDrawer() {
        Context context = terminalContext();
        assertAttr("drawer", DRAWER, context, R.attr.termuxActivityDrawerBackground);
        assertAttr("settings icon", ACTION, context, R.attr.termuxActivityDrawerImageTint);
        assertAttr("failed session", ERROR, context, R.attr.omatermColorError);

        View item = LayoutInflater.from(context).inflate(R.layout.item_terminal_sessions_list,
            new FrameLayout(context), false);
        item.setActivated(true);
        LayerDrawable selected = (LayerDrawable) item.getBackground().getCurrent();
        assertShapeColor("strip", ACTION, selected.getDrawable(0));
        assertShapeColor("selected session", SELECTED, selected.getDrawable(1));
    }

}
