package com.termux.app;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;

import com.termux.BuildConfig;
import com.termux.R;
import com.termux.app.activities.SettingsActivity;
import com.termux.shared.termux.TermuxConstants;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks that the OmaTerm branding is shown, and that it does not change the identity used by Termux packages and plugins. */
@RunWith(RobolectricTestRunner.class)
public class OmaTermBrandingTest {

    private final Context mContext = RuntimeEnvironment.getApplication();

    @Test
    public void testVisibleNames() throws Exception {
        PackageManager packageManager = mContext.getPackageManager();
        Assert.assertEquals("OmaTerm", mContext.getApplicationInfo().loadLabel(packageManager).toString());

        Assert.assertEquals("OmaTerm", getActivityLabel(TermuxActivity.class));
        Assert.assertEquals("OmaTerm Settings", getActivityLabel(SettingsActivity.class));
        Assert.assertEquals("Terminal", mContext.getString(R.string.termux_preferences_title));
        Assert.assertEquals("About OmaTerm", mContext.getString(R.string.about_preference_title));
    }

    private String getActivityLabel(Class<?> activity) throws Exception {
        for (ActivityInfo info : mContext.getPackageManager()
            .getPackageInfo(mContext.getPackageName(), PackageManager.GET_ACTIVITIES).activities) {
            if (info.name.equals(activity.getName()))
                return info.loadLabel(mContext.getPackageManager()).toString();
        }
        throw new AssertionError("Not in manifest: " + activity);
    }

    @Test
    public void testUpstreamIdentityIsKept() {
        Assert.assertEquals("com.termux", BuildConfig.APPLICATION_ID);
        Assert.assertEquals("com.termux", mContext.getPackageName());
        Assert.assertEquals("Termux", TermuxConstants.TERMUX_APP_NAME);
        Assert.assertEquals("/data/data/com.termux/files/usr", TermuxConstants.TERMUX_PREFIX_DIR_PATH);
    }

    @Test
    public void testVersionsAreSeparate() {
        Assert.assertEquals("0.6.3", BuildConfig.OMATERM_VERSION_NAME);

        // Exported as TERMUX_VERSION. CI builds append the commit hash as build metadata.
        Assert.assertTrue(BuildConfig.VERSION_NAME, BuildConfig.VERSION_NAME.matches("0\\.118\\.0([-+].*)?"));

        // Counts OmaTerm releases, and is exported as TERMUX_APP__VERSION_CODE. Must increase for every release.
        Assert.assertEquals(100007, BuildConfig.VERSION_CODE);
    }

    /** The release tooling reads these from the APK. */
    @Test
    public void testReleaseMetadata() throws Exception {
        Bundle metaData = mContext.getPackageManager()
            .getApplicationInfo(mContext.getPackageName(), PackageManager.GET_META_DATA).metaData;
        Assert.assertEquals(BuildConfig.OMATERM_VERSION_NAME, metaData.getString("com.termux.OMATERM_VERSION_NAME"));
        Assert.assertEquals(BuildConfig.TERMUX_PACKAGE_VARIANT, metaData.getString("com.termux.OMATERM_PACKAGE_VARIANT"));
    }

    @Test
    public void testAbout() {
        String about = OmaTermInfo.getAboutMarkdownString(mContext);

        Assert.assertTrue(about, about.startsWith("## OmaTerm v0.6.3\n"));
        Assert.assertTrue(about, about.contains(BuildConfig.VERSION_NAME));
        Assert.assertTrue(about, about.contains("https://github.com/termux/termux-app"));
        Assert.assertTrue(about, about.contains("https://github.com/termux/termux-app/graphs/contributors"));
        Assert.assertTrue(about, about.contains("not an official Termux or Omarchy release"));
        Assert.assertTrue(about, about.contains("GPLv3 only"));
        Assert.assertTrue(about, about.contains("Apache 2.0"));
    }

    @Test
    public void testAboutLinksToUpstreamDonations() {
        for (String digest : new String[]{TermuxConstants.APK_RELEASE_GITHUB_SIGNING_CERTIFICATE_SHA256_DIGEST, "other"})
            Assert.assertTrue(digest, OmaTermInfo.getDonateMarkdownString(digest)
                .contains("(" + TermuxConstants.TERMUX_DONATE_URL + ")"));

        // Not allowed by the Play Store policy.
        Assert.assertEquals("", OmaTermInfo.getDonateMarkdownString(
            TermuxConstants.APK_RELEASE_GOOGLE_PLAYSTORE_SIGNING_CERTIFICATE_SHA256_DIGEST));
        Assert.assertEquals("", OmaTermInfo.getDonateMarkdownString(null));
    }

    @Test
    public void testIssuesAreReportedToOmaTerm() {
        Assert.assertTrue(OmaTermInfo.getReportIssueMarkdownString(mContext)
            .contains("https://github.com/fsilverio-dev/omaterm/issues"));
    }

    @Test
    @Config(sdk = 28)
    public void testAdaptiveIcon() {
        for (int icon : new int[]{R.mipmap.ic_launcher, R.mipmap.ic_launcher_round}) {
            AdaptiveIconDrawable drawable = (AdaptiveIconDrawable) mContext.getDrawable(icon);
            Assert.assertEquals(0xff2d353b, ((ColorDrawable) drawable.getBackground()).getColor());
            Assert.assertNotNull(drawable.getForeground());
        }
    }

    /** The icons before Android 8 repeat the paths of the adaptive one, since vectors cannot include others. */
    @Test
    public void testLegacyIconsMatchAdaptiveIcon() throws Exception {
        Matcher path = Pattern.compile("android:pathData=\"[^\"]+\"").matcher(readResource("drawable/ic_foreground.xml"));
        String icon = readResource("mipmap-anydpi/ic_launcher.xml");
        String roundIcon = readResource("mipmap-anydpi/ic_launcher_round.xml");

        int paths = 0;
        while (path.find()) {
            Assert.assertTrue(path.group(), icon.contains(path.group()));
            Assert.assertTrue(path.group(), roundIcon.contains(path.group()));
            paths++;
        }
        Assert.assertEquals(2, paths);
    }

    private String readResource(String name) throws Exception {
        // Gradle runs unit tests in the module directory.
        return new String(Files.readAllBytes(new File("src/main/res", name).toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void testBannerAndNotificationIconLoad() {
        Assert.assertNotNull(mContext.getDrawable(R.drawable.omaterm_banner));
        Assert.assertNotNull(mContext.getDrawable(R.drawable.ic_service_notification));
    }

}
