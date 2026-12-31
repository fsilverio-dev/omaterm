package com.termux.app;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.BuildConfig;
import com.termux.R;
import com.termux.shared.markdown.MarkdownUtils;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxUtils;

/** Branding, version and attribution info shown to users. */
public final class OmaTermInfo {

    public static final String GITHUB_REPO_URL = "https://github.com/fsilverio-dev/omaterm";
    public static final String GITHUB_ISSUES_URL = GITHUB_REPO_URL + "/issues";

    private OmaTermInfo() {}

    /** Get the markdown {@link String} shown at the top of the About screen. */
    @NonNull
    public static String getAboutMarkdownString(@NonNull Context context) {
        String appName = context.getString(R.string.application_name);
        String upstreamName = TermuxConstants.TERMUX_APP_NAME;
        String upstreamUrl = TermuxConstants.TERMUX_GITHUB_REPO_URL;

        return "## " + appName + " v" + BuildConfig.OMATERM_VERSION_NAME + "\n\n" +
            "An Omarchy-inspired visual fork of " + upstreamName + " for Android.\n\n" +
            "**" + upstreamName + " compatibility version**: `" + BuildConfig.VERSION_NAME + "`  \n" +
            "**Source code**: " + MarkdownUtils.getLinkMarkdownString(appName, GITHUB_REPO_URL) + "\n\n" +

            "### Credits\n\n" +
            appName + " is based on " + MarkdownUtils.getLinkMarkdownString(upstreamName, upstreamUrl) +
            ", created and maintained by its " +
            MarkdownUtils.getLinkMarkdownString("contributors", upstreamUrl + "/graphs/contributors") +
            ". It is an independent community project, and is not an official " + upstreamName +
            " or Omarchy release.\n\n" +
            "Terminal emulation is based on " +
            MarkdownUtils.getLinkMarkdownString("Terminal Emulator for Android",
                "https://github.com/jackpal/Android-Terminal-Emulator") + " (Apache 2.0). " +
            "The Everforest colours come from " +
            MarkdownUtils.getLinkMarkdownString("Omarchy", "https://github.com/omacom/omarchy") + " (MIT).\n\n" +

            "### Licence\n\n" +
            "Released under the " +
            MarkdownUtils.getLinkMarkdownString("GPLv3 only", "https://www.gnu.org/licenses/gpl-3.0.html") +
            " licence, with " +
            MarkdownUtils.getLinkMarkdownString("exceptions", GITHUB_REPO_URL + "/blob/HEAD/LICENSE.md") +
            " for some components.\n";
    }

    /**
     * Get the markdown {@link String} with the donation link of the upstream project, for the About screen.
     *
     * It is empty for Google Play Store releases, since Termux isn't exempted from the donation links restriction
     * of its policy, and if the signature is not known.
     * Check Fund solicitations: https://pay.google.com/intl/en_in/about/policy/
     */
    @NonNull
    public static String getDonateMarkdownString(@Nullable String signingCertificateSHA256Digest) {
        if (signingCertificateSHA256Digest == null || TermuxConstants.APK_RELEASE_GOOGLE_PLAYSTORE.equals(
            TermuxUtils.getAPKRelease(signingCertificateSHA256Digest))) return "";

        String upstreamName = TermuxConstants.TERMUX_APP_NAME;
        return "\n### Support " + upstreamName + "\n\n" +
            MarkdownUtils.getLinkMarkdownString("Donate to " + upstreamName, TermuxConstants.TERMUX_DONATE_URL) +
            ", the upstream project.\n";
    }

    /** Get the markdown {@link String} that directs reports to this project before the upstream ones. */
    @NonNull
    public static String getReportIssueMarkdownString(@NonNull Context context) {
        String appName = context.getString(R.string.application_name);

        return "## " + appName + " Issues\n\n" +
            "Report problems with this app to " +
            MarkdownUtils.getLinkMarkdownString(appName, GITHUB_ISSUES_URL) +
            " first. Only use the " + TermuxConstants.TERMUX_APP_NAME +
            " links below for problems that also occur in the official " + TermuxConstants.TERMUX_APP_NAME +
            " app, or in its packages.\n";
    }

}
