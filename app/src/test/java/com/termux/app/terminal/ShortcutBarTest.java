package com.termux.app.terminal;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.appcompat.widget.PopupMenu;

import com.termux.R;
import com.termux.app.terminal.NavigationSettings.Menu;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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

        List<View> items = getVisibleItems(bar.findViewById(R.id.shortcut_bar_items));
        Assert.assertEquals(ITEM_IDS.length, items.size());
        for (int i = 0; i < ITEM_IDS.length; i++) {
            TextView item = (TextView) items.get(i);
            Assert.assertEquals(ITEM_IDS[i], item.getId());
            Assert.assertEquals(width / ITEM_IDS.length, item.getMeasuredWidth());
            Assert.assertTrue(item.getMeasuredHeight() >= dpToPx(context, 48));
            Assert.assertEquals(0xffd3c6aa, item.getCurrentTextColor());
            Assert.assertNotNull(item.getCompoundDrawables()[1]);
            Assert.assertTrue(item.isClickable());
        }
    }

    private static List<View> getVisibleItems(ViewGroup items) {
        List<View> visible = new ArrayList<>();
        for (int i = 0; i < items.getChildCount(); i++)
            if (items.getChildAt(i).getVisibility() == View.VISIBLE) visible.add(items.getChildAt(i));
        return visible;
    }

    private static List<Integer> getVisibleIds(ViewGroup items) {
        List<Integer> ids = new ArrayList<>();
        for (View item : getVisibleItems(items)) ids.add(item.getId());
        return ids;
    }

    @Test
    public void testConfiguredShortcuts() {
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
            R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        View bar = LayoutInflater.from(context).inflate(R.layout.view_shortcut_bar, null);
        ViewGroup items = bar.findViewById(R.id.shortcut_bar_items);
        NavigationSettings settings = new NavigationSettings(context);

        settings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SHELL, false);
        settings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, true);
        settings.move(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, true);
        ShortcutBarController.updateShortcuts(items, settings.getItems(Menu.SHORTCUT_BAR));
        Assert.assertEquals(Arrays.asList(R.id.shortcut_watts, R.id.shortcut_ssh, R.id.shortcut_chatgpt,
            R.id.shortcut_sessions, R.id.shortcut_more), getVisibleIds(items));

        settings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.WATTS, false);
        settings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SSH, false);
        settings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.SESSIONS, false);
        ShortcutBarController.updateShortcuts(items, settings.getItems(Menu.SHORTCUT_BAR));
        Assert.assertEquals(Arrays.asList(R.id.shortcut_chatgpt, R.id.shortcut_more), getVisibleIds(items));

        settings.restoreDefaults();
        ShortcutBarController.updateShortcuts(items, settings.getItems(Menu.SHORTCUT_BAR));
        Assert.assertEquals(Arrays.asList(R.id.shortcut_watts, R.id.shortcut_shell, R.id.shortcut_ssh,
            R.id.shortcut_sessions, R.id.shortcut_more), getVisibleIds(items));
    }

    @Test
    public void testFiveShortcutsAndMoreOnNarrowScreen() {
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
            R.style.Theme_TermuxActivity_DayNight_NoActionBar);
        View bar = LayoutInflater.from(context).inflate(R.layout.view_shortcut_bar, null);
        ViewGroup items = bar.findViewById(R.id.shortcut_bar_items);
        NavigationSettings settings = new NavigationSettings(context);
        Assert.assertTrue(settings.setVisible(Menu.SHORTCUT_BAR, NavigationAction.CHATGPT, true));
        ShortcutBarController.updateShortcuts(items, settings.getItems(Menu.SHORTCUT_BAR));

        int width = dpToPx(context, 320);
        bar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dpToPx(context, 480), View.MeasureSpec.AT_MOST));

        List<String> labels = new ArrayList<>();
        int usedWidth = 0;
        for (View item : getVisibleItems(items)) {
            labels.add(String.valueOf(((TextView) item).getText()));
            Assert.assertTrue("Touch target", item.getMeasuredWidth() >= dpToPx(context, 48));
            Assert.assertEquals(1, ((TextView) item).getLineCount());
            usedWidth += item.getMeasuredWidth();
        }
        Assert.assertEquals(Arrays.asList("CLI", "Shell", "SSH", "Sessions", "Assistant", "More"), labels);
        Assert.assertTrue(usedWidth <= width);
    }

    @Test
    public void testMoreMenu() {
        for (OmaTermTheme theme : OmaTermTheme.values()) {
            Context context = ThemeManager.createThemedContext(RuntimeEnvironment.getApplication(), theme);
            PopupMenu popup = new PopupMenu(context, new View(context));
            ShortcutBarController.addMenuItems(popup.getMenu(),
                new NavigationSettings(context).getVisibleActions(Menu.MORE));

            List<String> titles = new ArrayList<>();
            for (int i = 0; i < popup.getMenu().size(); i++) {
                MenuItem item = popup.getMenu().getItem(i);
                titles.add(String.valueOf(item.getTitle()));
                Assert.assertNotNull(theme + " " + item.getTitle(), item.getIcon());
                Assert.assertEquals(dpToPx(context, 22), item.getIcon().getIntrinsicWidth());
            }
            Assert.assertEquals(Arrays.asList("Set session name", "Recovery session", "Show extra keys", "Keyboard",
                "Copy transcript", "Paste", "Clear", "Assistant", "Assistant conversations", "Settings"), titles);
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

}
