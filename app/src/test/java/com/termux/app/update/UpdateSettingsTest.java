package com.termux.app.update;

import android.content.Context;

import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateFixtures.FakeHttpClient;
import com.termux.app.update.UpdateSettings.Source;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Collections;

import static com.termux.app.update.UpdateFixtures.installedApp;

/** Checks how the update source is stored, and that only the selected one is used. */
@RunWith(RobolectricTestRunner.class)
public class UpdateSettingsTest {

    private final Context mContext = RuntimeEnvironment.getApplication();
    private final UpdateSettings mSettings = new UpdateSettings(mContext);

    private void put(String key, String value) {
        mContext.getSharedPreferences(UpdateSettings.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putString(key, value).commit();
    }

    private Reason getError(FakeHttpClient client) {
        try {
            new SelectedReleaseSource(mSettings, client).findUpdate(installedApp(), () -> {});
        } catch (UpdateException e) {
            return e.reason;
        }
        return null;
    }

    @Test
    public void testDefaults() {
        Assert.assertEquals(Source.PRIVATE, mSettings.getSource());
        Assert.assertNull(mSettings.getPrivateUrl());
        Assert.assertFalse(mSettings.isConfigured());
    }

    @Test
    public void testPersistence() {
        Assert.assertTrue(mSettings.setPrivateUrl(" https://Updates.example.com/omaterm "));
        mSettings.setSource(Source.GITHUB);

        UpdateSettings settings = new UpdateSettings(mContext);
        Assert.assertEquals(Source.GITHUB, settings.getSource());
        Assert.assertEquals("https://updates.example.com/omaterm/", settings.getPrivateUrl());

        settings.setSource(Source.PRIVATE);
        Assert.assertEquals(Source.PRIVATE, new UpdateSettings(mContext).getSource());
        Assert.assertTrue(mSettings.isConfigured());
    }

    @Test
    public void testInvalidUrlIsNotStored() {
        Assert.assertTrue(mSettings.setPrivateUrl("https://updates.example.com/"));
        for (String url : new String[]{"updates.example.com", "http://updates.example.com/", "https://a:b@example.com/"}) {
            Assert.assertFalse(url, mSettings.setPrivateUrl(url));
            Assert.assertEquals("https://updates.example.com/", mSettings.getPrivateUrl());
        }
        Assert.assertTrue(mSettings.setPrivateUrl(" "));
        Assert.assertNull(mSettings.getPrivateUrl());
    }

    @Test
    public void testUnknownStoredValues() {
        put(UpdateSettings.KEY_SOURCE, "other");
        put(UpdateSettings.KEY_PRIVATE_URL, "http://updates.example.com/");
        Assert.assertEquals(Source.PRIVATE, mSettings.getSource());
        Assert.assertFalse(mSettings.isConfigured());
    }

    @Test
    public void testNoFallbackToGitHub() throws Exception {
        FakeHttpClient client = UpdateFixtures.clientWithUpdate();
        Assert.assertEquals(Reason.NOT_CONFIGURED, getError(client));
        Assert.assertEquals(Collections.emptyList(), client.requests);

        Assert.assertTrue(mSettings.setPrivateUrl("https://updates.example.com/"));
        Assert.assertEquals(Reason.MISSING_INDEX, getError(client));
        Assert.assertEquals(Collections.singletonList("https://updates.example.com/latest.json"), client.requests);

        client.requests.clear();
        mSettings.setSource(Source.GITHUB);
        Assert.assertNull(getError(client));
        Assert.assertEquals(GitHubReleases.RELEASES_URL, client.requests.get(0));
    }

}
