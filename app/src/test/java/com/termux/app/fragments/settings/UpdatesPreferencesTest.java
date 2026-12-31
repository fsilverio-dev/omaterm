package com.termux.app.fragments.settings;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.BuildConfig;
import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.update.UpdateFixtures;
import com.termux.app.update.UpdateFixtures.QueueExecutor;
import com.termux.app.update.UpdateManager;
import com.termux.app.update.UpdateSettings;
import com.termux.app.update.UpdateSettings.Source;
import com.termux.app.update.UpdateState.Phase;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity.IntentForResult;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Checks the Updates page with a synthetic release, up to the intent for the package installer. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class UpdatesPreferencesTest {

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final UpdateSettings mSettings = new UpdateSettings(mContext);
    private final QueueExecutor mWorker = new QueueExecutor();
    private final UpdateFixtures.FakeHandoff mHandoff = new UpdateFixtures.FakeHandoff();
    private UpdateManager mManager;
    private ActivityController<SettingsActivity> mController;

    @Before
    public void setUp() throws Exception {
        mManager = UpdateFixtures.manager(UpdateFixtures.installedApp(), UpdateFixtures.clientWithUpdate(),
            new UpdateFixtures.FakeInspector(), mHandoff, new File(mContext.getCacheDir(), UpdateManager.DIRECTORY_NAME), mWorker);
        UpdateManager.setInstance(mManager);
        mSettings.setSource(Source.GITHUB);

        mController = Robolectric.buildActivity(SettingsActivity.class).setup();
        ShadowLooper.idleMainLooper();
        click("updates");
    }

    @After
    public void tearDown() {
        UpdateManager.setInstance(null);
    }

    private SettingsActivity getActivity() {
        return mController.get();
    }

    private Preference find(String key) {
        PreferenceFragmentCompat page = (PreferenceFragmentCompat) getActivity().getSupportFragmentManager()
            .findFragmentById(R.id.settings);
        Assert.assertNotNull(page);
        Preference preference = page.findPreference(key);
        Assert.assertNotNull(key, preference);
        return preference;
    }

    private void click(String key) {
        find(key).performClick();
        ShadowLooper.idleMainLooper();
    }

    private void runWorker() {
        mWorker.runAll();
        ShadowLooper.idleMainLooper();
    }

    private void assertVisible(String... keys) {
        List<String> visible = new ArrayList<>();
        for (String key : new String[]{"updates_available", "updates_progress", "updates_cancel", "updates_download",
            "updates_install", "updates_error"})
            if (find(key).isVisible()) visible.add(key);
        Assert.assertEquals(Arrays.asList(keys), visible);
    }

    private void checkAndDownload() {
        click("updates_check");
        runWorker();
        click("updates_download");
        runWorker();
        Assert.assertEquals(Phase.READY, mManager.getState().phase);
    }

    @Test
    public void testInstalledVersion() {
        Assert.assertEquals("OmaTerm 0.4.0", String.valueOf(find("updates_installed").getTitle()));
        Assert.assertTrue(String.valueOf(find("updates_installed").getSummary()).contains("100001"));
        String bootstrap = String.valueOf(find("updates_bootstrap").getSummary());
        Assert.assertTrue(bootstrap, bootstrap.contains("apt-android-7") && bootstrap.contains("arm64-v8a"));
        String certificate = String.valueOf(find("updates_certificate").getSummary());
        Assert.assertTrue(certificate, certificate.startsWith("AB:AB:"));
        Assert.assertTrue(certificate, certificate.contains("Release certificate of OmaTerm"));
        Assert.assertEquals("01:23:AB", UpdatesPreferencesFragment.formatDigest("0123ab"));
        assertVisible();
    }

    /** Like choosing an entry or entering a text in the dialog of the preference. */
    private void change(String key, String value) {
        Assert.assertFalse("The page shows the stored value itself", find(key).callChangeListener(value));
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void testSource() {
        ListPreference source = (ListPreference) find("updates_source");
        Assert.assertEquals("github", source.getValue());
        Assert.assertEquals("GitHub", String.valueOf(source.getSummary()));
        Assert.assertFalse(find("updates_private_url").isVisible());
        click("updates_check");
        runWorker();
        assertVisible("updates_available", "updates_download");

        change("updates_source", "private");
        Assert.assertEquals(Source.PRIVATE, mSettings.getSource());
        Assert.assertEquals("private", source.getValue());
        assertVisible();
        EditTextPreference url = (EditTextPreference) find("updates_private_url");
        Assert.assertTrue(url.isVisible());
        Assert.assertEquals("Not set", String.valueOf(url.getSummary()));
        Assert.assertFalse(find("updates_check").isEnabled());

        change("updates_private_url", "http://updates.example.com");
        Assert.assertNull(mSettings.getPrivateUrl());
        Assert.assertFalse(find("updates_check").isEnabled());

        change("updates_private_url", "https://updates.example.com");
        Assert.assertEquals("https://updates.example.com/", mSettings.getPrivateUrl());
        Assert.assertEquals("https://updates.example.com/", String.valueOf(url.getSummary()));
        Assert.assertEquals("https://updates.example.com/", url.getText());
        Assert.assertTrue(find("updates_check").isEnabled());

        mController.recreate();
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("private", ((ListPreference) find("updates_source")).getValue());
        Assert.assertEquals("https://updates.example.com/", String.valueOf(find("updates_private_url").getSummary()));
    }

    @Test
    public void testCheckAndDownload() {
        click("updates_check");
        Assert.assertFalse(find("updates_check").isEnabled());
        assertVisible("updates_cancel");

        runWorker();
        Assert.assertTrue(find("updates_check").isEnabled());
        Assert.assertEquals("OmaTerm 0.5.0 is available", String.valueOf(find("updates_available").getTitle()));
        assertVisible("updates_available", "updates_download");

        click("updates_download");
        assertVisible("updates_available", "updates_progress", "updates_cancel");
        Assert.assertEquals(0, ((ProgressPreference) find("updates_progress")).getPercent());

        runWorker();
        assertVisible("updates_available", "updates_install");
    }

    @Test
    public void testCancel() {
        click("updates_check");
        click("updates_cancel");
        runWorker();
        assertVisible();
    }

    /** Like after a theme change. The download belongs to the process, and the new page must show it. */
    @Test
    public void testStateSurvivesRecreation() {
        click("updates_check");
        runWorker();
        click("updates_download");

        SettingsActivity oldActivity = getActivity();
        mController.recreate();
        ShadowLooper.idleMainLooper();
        Assert.assertNotSame(oldActivity, getActivity());
        assertVisible("updates_available", "updates_progress", "updates_cancel");

        runWorker();
        assertVisible("updates_available", "updates_install");
    }

    @Test
    public void testPermissionIsRequested() {
        checkAndDownload();
        Shadows.shadowOf(mContext.getPackageManager()).setCanRequestPackageInstalls(false);
        click("updates_install");

        IntentForResult request = Shadows.shadowOf(getActivity()).getNextStartedActivityForResult();
        Assert.assertNotNull(request);
        Assert.assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, request.intent.getAction());
        Assert.assertEquals(Uri.parse("package:" + BuildConfig.APPLICATION_ID), request.intent.getData());

        Shadows.shadowOf(getActivity()).receiveResult(request.intent, Activity.RESULT_CANCELED, null);
        ShadowLooper.idleMainLooper();
        assertVisible("updates_available", "updates_install", "updates_error");
    }

    /** The only test that creates a content URI, since FileProvider caches the directory of the first one. */
    @Test
    public void testInstall() {
        checkAndDownload();
        Shadows.shadowOf(mContext.getPackageManager()).setCanRequestPackageInstalls(true);
        click("updates_install");
        runWorker();
        Assert.assertNull("Must be confirmed first", Shadows.shadowOf(getActivity()).getNextStartedActivityForResult());

        InstallUpdateDialogFragment dialog = (InstallUpdateDialogFragment) getActivity().getSupportFragmentManager()
            .findFragmentByTag(InstallUpdateDialogFragment.TAG);
        Assert.assertNotNull(dialog);
        ((AlertDialog) dialog.requireDialog()).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        runWorker();

        IntentForResult request = Shadows.shadowOf(getActivity()).getNextStartedActivityForResult();
        Assert.assertNotNull(request);
        Assert.assertEquals(Intent.ACTION_INSTALL_PACKAGE, request.intent.getAction());
        Assert.assertEquals(Uri.parse("content://com.termux.updates/updates/" + UpdateManager.APK_NAME), request.intent.getData());
        Assert.assertEquals("application/vnd.android.package-archive", request.intent.getType());
        Assert.assertEquals("Only reading", Intent.FLAG_GRANT_READ_URI_PERMISSION, request.intent.getFlags() &
            (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));

        Shadows.shadowOf(getActivity()).receiveResult(request.intent, Activity.RESULT_CANCELED, null);
        ShadowLooper.idleMainLooper();
        assertVisible("updates_available", "updates_install", "updates_error");
        Assert.assertEquals(mContext.getString(R.string.update_error_install_cancelled),
            String.valueOf(find("updates_error").getSummary()));

        // Returning later must not replace the reason.
        mController.pause().resume();
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(mContext.getString(R.string.update_error_install_cancelled),
            String.valueOf(find("updates_error").getSummary()));

        // The installer is left without a result, and the update can be tried again.
        click("updates_install");
        dialog = (InstallUpdateDialogFragment) getActivity().getSupportFragmentManager()
            .findFragmentByTag(InstallUpdateDialogFragment.TAG);
        Assert.assertNotNull(dialog);
        ((AlertDialog) dialog.requireDialog()).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        runWorker();
        Assert.assertNotNull(Shadows.shadowOf(getActivity()).getNextStartedActivityForResult());
        assertVisible("updates_available", "updates_install");
        mController.pause().resume();
        ShadowLooper.idleMainLooper();
        assertVisible("updates_available", "updates_install", "updates_error");
        Assert.assertEquals(mContext.getString(R.string.update_error_install_incomplete),
            String.valueOf(find("updates_error").getSummary()));

        // It was completed after all.
        mHandoff.installedVersionCode = 100002;
        mController.pause().resume();
        ShadowLooper.idleMainLooper();
        assertVisible();
        Assert.assertEquals(mContext.getString(R.string.msg_update_installed), ShadowToast.getTextOfLatestToast());
    }

}
