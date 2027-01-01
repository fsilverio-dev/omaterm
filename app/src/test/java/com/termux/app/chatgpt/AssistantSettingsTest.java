package com.termux.app.chatgpt;

import android.content.Context;
import android.net.Uri;
import android.widget.ListView;

import androidx.preference.ListPreference;

import androidx.appcompat.app.AlertDialog;

import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.fragments.settings.AssistantPreferencesFragment;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
public class AssistantSettingsTest {
    private final Context context = RuntimeEnvironment.getApplication();

    @Test
    public void testPreferredProviderAndLegacyMode() {
        Assert.assertNull(AssistantSettings.preferred(context));
        AssistantSettings.preferences(context).edit()
            .putBoolean(AssistantSettings.EMBEDDED, true)
            .putString(AssistantSettings.DEFAULT, AssistantProvider.CLAUDE.name()).apply();
        Assert.assertTrue(EmbeddedAssistant.isEnabled(context));
        Assert.assertEquals(AssistantProvider.CLAUDE, AssistantSettings.preferred(context));
        AssistantSettings.select(context, AssistantProvider.GEMINI);
        Assert.assertEquals(AssistantProvider.GEMINI, AssistantSettings.preferred(context));
        AssistantSettings.preferences(context).edit().putBoolean(AssistantSettings.REMEMBER, false).apply();
        AssistantSettings.forgetSelection(context);
        AssistantSettings.select(context, AssistantProvider.CHATGPT);
        Assert.assertEquals(AssistantProvider.CLAUDE, AssistantSettings.preferred(context));
    }

    @Test
    public void testPickerOpensOfficialProviderAndRemembersIt() {
        ChatGptLauncherTest.TestActivity activity =
            Robolectric.buildActivity(ChatGptLauncherTest.TestActivity.class).setup().get();
        AssistantLauncher.openPreferred(activity);
        AssistantPicker picker = (AssistantPicker) activity.getSupportFragmentManager()
            .findFragmentByTag(AssistantPicker.TAG);
        Assert.assertNotNull(picker);
        android.widget.TextView title = picker.requireDialog().findViewById(androidx.appcompat.R.id.alertTitle);
        Assert.assertEquals("Assistant", title.getText().toString());
        ListView providers = ((AlertDialog) picker.requireDialog()).getListView();
        Assert.assertEquals(3, providers.getCount());
        for (int i = 0; i < providers.getCount(); i++) {
            android.widget.TextView label = providers.getAdapter().getView(i, null, providers)
                .findViewById(android.R.id.text1);
            Assert.assertEquals(AssistantProvider.values()[i].title, label.getText().toString());
            Assert.assertNotNull(label.getCompoundDrawablesRelative()[0]);
        }
        providers.performItemClick(providers.getAdapter().getView(1, null, providers), 1, 1);
        Assert.assertEquals(AssistantProvider.CLAUDE, AssistantSettings.preferred(activity));
        Assert.assertEquals("https://claude.ai/", activity.mStarted.get(0).getDataString());
    }

    @Test
    public void testSettingsRouteUsesAssistantPage() {
        Assert.assertTrue(SettingsActivity.createPage(SettingsActivity.PAGE_CHATGPT)
            instanceof AssistantPreferencesFragment);
    }

    @Test
    public void testModePersistsAndResetRequiresConfirmation() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class,
            SettingsActivity.newInstance(context, SettingsActivity.PAGE_CHATGPT)).setup().get();
        ShadowLooper.idleMainLooper();
        AssistantPreferencesFragment fragment = (AssistantPreferencesFragment)
            activity.getSupportFragmentManager().findFragmentById(R.id.settings);
        ListPreference mode = fragment.findPreference("assistant_browser_mode");
        Assert.assertNotNull(mode);
        Assert.assertEquals("custom_tab", mode.getValue());
        Assert.assertTrue(mode.callChangeListener("embedded"));
        Assert.assertTrue(EmbeddedAssistant.isEnabled(context));
        Assert.assertNull(fragment.findPreference("chatgpt_add_project"));
        androidx.preference.CheckBoxPreference continuation = fragment.findPreference(AssistantSettings.CONTINUE_SESSION);
        Assert.assertTrue(continuation.isChecked());
        continuation.setChecked(false);
        Assert.assertFalse(AssistantSettings.continuesSession(context));
        Assert.assertTrue(AssistantSettings.preferences(context).getBoolean(AssistantSettings.REMEMBER, true));

        androidx.preference.Preference reset = fragment.findPreference("reset_website_data");
        Assert.assertNotNull(reset);
        reset.performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        Assert.assertEquals(0, AssistantSettings.preferences(context).getLong(AssistantSettings.RESET, 0));
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        Assert.assertEquals(0, AssistantSettings.preferences(context).getLong(AssistantSettings.RESET, 0));
    }

    @Test
    public void testProviderOriginsRejectLookalikesAndCrossProviderLinks() {
        Assert.assertTrue(AssistantProvider.CHATGPT.allows(Uri.parse("https://auth.openai.com/log-in"), false));
        Assert.assertTrue(AssistantProvider.CLAUDE.allows(Uri.parse("https://claude.ai/login"), false));
        Assert.assertTrue(AssistantProvider.GEMINI.allows(Uri.parse("https://accounts.google.com/"), false));
        for (String url : new String[]{"http://chatgpt.com/", "https://chatgpt.com.example.org/",
            "https://accounts.google.com.example.org/", "https://claude.ai/", "https://user@chatgpt.com/",
            "https://chatgpt.com:8443/", "file:///chatgpt.com"})
            Assert.assertFalse(url, AssistantProvider.CHATGPT.allows(Uri.parse(url), true));
    }
}
