package com.termux.app.terminal;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.termux.R;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class ShortcutBarTest {

    private static final int[] ITEM_IDS = {
        R.id.shortcut_watts, R.id.shortcut_shell, R.id.shortcut_ssh, R.id.shortcut_sessions, R.id.shortcut_more
    };

    private int dpToPx(Context context, int dp) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp,
            context.getResources().getDisplayMetrics()));
    }

    @Test
    public void testLayout() {
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
            R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        View bar = LayoutInflater.from(context).inflate(R.layout.view_shortcut_bar, null);

        int width = dpToPx(context, 360);
        bar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dpToPx(context, 640), View.MeasureSpec.AT_MOST));

        // The bar is 56dp, unless the text is too tall for the minimum item height. The line height comes
        // from the font of the test environment instead of a device, so it must not be assumed to fit.
        TextView firstItem = bar.findViewById(ITEM_IDS[0]);
        Assert.assertEquals(dpToPx(context, 55), firstItem.getMinHeight());
        Assert.assertEquals(dpToPx(context, 22), firstItem.getCompoundDrawables()[1].getBounds().height());
        int lineHeight = firstItem.getLayout().getLineTop(1);
        int contentHeight = dpToPx(context, 7) + dpToPx(context, 22) + dpToPx(context, 2) + lineHeight + dpToPx(context, 5);
        Assert.assertEquals("line height " + lineHeight,
            dpToPx(context, 1) + Math.max(dpToPx(context, 55), contentHeight), bar.getMeasuredHeight());
        Assert.assertEquals(0xff2d353b, ((ColorDrawable) bar.getBackground()).getColor());
        Assert.assertEquals(0xff475258,
            ((ColorDrawable) bar.findViewById(R.id.shortcut_bar_separator).getBackground()).getColor());

        ViewGroup items = bar.findViewById(R.id.shortcut_bar_items);
        Assert.assertEquals(ITEM_IDS.length, items.getChildCount());
        for (int i = 0; i < ITEM_IDS.length; i++) {
            TextView item = (TextView) items.getChildAt(i);
            Assert.assertEquals(ITEM_IDS[i], item.getId());
            Assert.assertEquals(width / ITEM_IDS.length, item.getMeasuredWidth());
            Assert.assertTrue(item.getMeasuredHeight() >= dpToPx(context, 48));
            Assert.assertEquals(0xffd3c6aa, item.getCurrentTextColor());
            Assert.assertNotNull(item.getCompoundDrawables()[1]);
            Assert.assertTrue(item.isClickable());
        }
    }

    @Test
    public void testExtraKeysHiddenByDefaultButPreferenceKept() {
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(RuntimeEnvironment.getApplication());
        Assert.assertNotNull(preferences);
        Assert.assertFalse(preferences.shouldShowTerminalToolbar());

        Assert.assertTrue(preferences.toogleShowTerminalToolbar());
        Assert.assertTrue(preferences.shouldShowTerminalToolbar());
    }

    @Test
    public void testActionWaitsForWindowFocus() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        View view = controller.get().getWindow().getDecorView();
        AtomicInteger runs = new AtomicInteger();

        controller.windowFocusChanged(false);
        ShadowLooper.idleMainLooper();
        ShortcutBarController.runWithWindowFocus(view, runs::incrementAndGet);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("Must not run while a popup has focus", 0, runs.get());

        controller.windowFocusChanged(true);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(1, runs.get());

        // Must not run again for later focus changes.
        controller.windowFocusChanged(false);
        controller.windowFocusChanged(true);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(1, runs.get());
    }

    @Test
    public void testResolveWattsExecutable() {
        String defaultPath = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/watts";
        Assert.assertEquals(defaultPath, ShortcutBarController.resolveWattsExecutable(null).getPath());
        Assert.assertEquals(defaultPath, ShortcutBarController.resolveWattsExecutable("  ").getPath());
        Assert.assertEquals(TermuxConstants.TERMUX_HOME_DIR_PATH + "/bin/w",
            ShortcutBarController.resolveWattsExecutable("~/bin/w").getPath());
        Assert.assertFalse(ShortcutBarController.resolveWattsExecutable("watts").isAbsolute());
    }

    @Test
    public void testIsCommandForExecutable() {
        ExecutionCommand command = new ExecutionCommand();

        command.executable = "/bin/watts";
        Assert.assertTrue(ShortcutBarController.isCommandForExecutable(command, "/bin/watts"));

        command.executable = "/bin/bash";
        command.arguments = new String[]{"bash", "/bin/watts"};
        Assert.assertTrue(ShortcutBarController.isCommandForExecutable(command, "/bin/watts"));

        command.arguments = new String[]{"-bash"};
        Assert.assertFalse(ShortcutBarController.isCommandForExecutable(command, "/bin/watts"));
    }

}
