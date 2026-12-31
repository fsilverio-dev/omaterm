package com.termux.app.fragments.settings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.text.InputType;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.FragmentManager;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.models.UserAction;
import com.termux.app.update.ApkInstaller;
import com.termux.app.update.AvailableUpdate;
import com.termux.app.update.InstalledApp;
import com.termux.app.update.UpdateException;
import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateManager;
import com.termux.app.update.UpdateSettings;
import com.termux.app.update.UpdateSettings.Source;
import com.termux.app.update.UpdateState;
import com.termux.app.update.UpdateState.Phase;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.models.ReportInfo;
import com.termux.shared.termux.TermuxConstants;

import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.Objects;

/**
 * Shows the installed version and the state of {@link UpdateManager}, which outlives this fragment. Everything is
 * shown again when the fragment starts, so nothing has to be saved when the activity is recreated.
 */
@Keep
public class UpdatesPreferencesFragment extends PreferenceFragmentCompat implements UpdateManager.Listener {

    static final String KEY_INSTALLED = "updates_installed";
    static final String KEY_BOOTSTRAP = "updates_bootstrap";
    static final String KEY_CERTIFICATE = "updates_certificate";
    static final String KEY_SOURCE = "updates_source";
    static final String KEY_PRIVATE_URL = "updates_private_url";
    static final String KEY_CHECK = "updates_check";
    static final String KEY_AVAILABLE = "updates_available";
    static final String KEY_PROGRESS = "updates_progress";
    static final String KEY_CANCEL = "updates_cancel";
    static final String KEY_DOWNLOAD = "updates_download";
    static final String KEY_INSTALL = "updates_install";
    static final String KEY_ERROR = "updates_error";

    private UpdateManager mManager;
    private UpdateSettings mSettings;
    /** Set from opening the package installer until it covers this page, which can be resumed in between. */
    private boolean mIsInstallerOpening;

    // Registered here, so that a recreated fragment also gets the result.
    private final ActivityResultLauncher<Intent> mInstaller = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(), this::onInstallerResult);
    private final ActivityResultLauncher<Intent> mPermission = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(), result -> onPermissionResult());

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        mManager = UpdateManager.getInstance(requireContext());
        mSettings = new UpdateSettings(requireContext());
        setPreferencesFromResource(R.xml.updates_preferences, rootKey);
        showInstalledApp(mManager.getInstalledApp());
        configureSource();

        setAction(KEY_CHECK, () -> mManager.check());
        setAction(KEY_AVAILABLE, this::showReleaseNotes);
        setAction(KEY_CANCEL, () -> mManager.cancel());
        setAction(KEY_DOWNLOAD, () -> mManager.download());
        setAction(KEY_INSTALL, this::install);
    }

    @Override
    public void onStart() {
        super.onStart();
        showSource();
        mManager.addListener(this);
        onUpdateStateChanged(mManager.getState());
    }

    @Override
    public void onResume() {
        super.onResume();
        // The result of the installer, if there is one, is received before this.
        if (!mIsInstallerOpening) reconcileInstall();
    }

    @Override
    public void onPause() {
        mIsInstallerOpening = false;
        super.onPause();
    }

    /** Returns whether the update that was handed to the package installer is installed. */
    private boolean reconcileInstall() {
        if (!mManager.reconcileInstall()) return false;
        Toast.makeText(requireContext(), R.string.msg_update_installed, Toast.LENGTH_LONG).show();
        return true;
    }

    @Override
    public void onStop() {
        mManager.removeListener(this);
        super.onStop();
    }

    @NonNull
    private <T extends Preference> T find(@NonNull String key) {
        T preference = findPreference(key);
        if (preference == null) throw new IllegalStateException("No preference " + key);
        return preference;
    }

    private void setAction(@NonNull String key, @NonNull Runnable action) {
        find(key).setOnPreferenceClickListener(preference -> {
            action.run();
            return true;
        });
    }



    private void configureSource() {
        find(KEY_SOURCE).setOnPreferenceChangeListener((preference, value) -> {
            Source source = Source.of(String.valueOf(value));
            if (source != mSettings.getSource()) {
                mSettings.setSource(source);
                onSourceChanged();
            }
            // Already shown.
            return false;
        });

        EditTextPreference privateUrl = find(KEY_PRIVATE_URL);
        privateUrl.setSummaryProvider(preference -> {
            String url = mSettings.getPrivateUrl();
            return url == null ? getString(R.string.updates_private_url_not_set) : url;
        });
        privateUrl.setOnBindEditTextListener(editText -> {
            editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            editText.setSelection(editText.getText().length());
        });
        privateUrl.setOnPreferenceChangeListener((preference, value) -> {
            String oldUrl = mSettings.getPrivateUrl();
            if (!mSettings.setPrivateUrl(String.valueOf(value)))
                Toast.makeText(requireContext(), R.string.error_updates_invalid_private_url, Toast.LENGTH_LONG).show();
            else if (!Objects.equals(oldUrl, mSettings.getPrivateUrl()))
                onSourceChanged();
            // The normalized URL is already shown.
            return false;
        });
    }

    private void onSourceChanged() {
        showSource();
        mManager.onSourceChanged();
    }

    private void showSource() {
        Source source = mSettings.getSource();
        ListPreference sourcePreference = find(KEY_SOURCE);
        sourcePreference.setValue(source.getValue());
        EditTextPreference privateUrl = find(KEY_PRIVATE_URL);
        privateUrl.setText(mSettings.getPrivateUrl());
        privateUrl.setVisible(source == Source.PRIVATE);
    }

    private void showInstalledApp(@NonNull InstalledApp app) {
        Preference installed = find(KEY_INSTALLED);
        installed.setTitle(getString(R.string.updates_installed_title, app.releaseVersion));
        installed.setSummary(getString(R.string.updates_installed_summary, app.versionCode));
        find(KEY_BOOTSTRAP).setSummary(getString(R.string.updates_bootstrap_summary, app.variant, app.abi));

        String summary;
        if (app.signers.isEmpty()) {
            summary = getString(R.string.updates_certificate_unknown);
        } else {
            StringBuilder digests = new StringBuilder();
            for (Iterator<String> signers = app.signers.iterator(); signers.hasNext(); )
                digests.append(formatDigest(signers.next())).append(signers.hasNext() ? "\n" : "");
            summary = getString(app.isReleaseSigned() ? R.string.updates_certificate_release :
                R.string.updates_certificate_other, digests);
        }
        find(KEY_CERTIFICATE).setSummary(summary);
    }

    /** Format a digest like {@code keytool}, which docs/releasing.md uses to show the one of the signing key. */
    @VisibleForTesting
    @NonNull
    static String formatDigest(@NonNull String digest) {
        return digest.toUpperCase(Locale.ROOT).replaceAll("(..)(?!$)", "$1:");
    }

    @Override
    public void onUpdateStateChanged(@NonNull UpdateState state) {
        // Shows the next state itself.
        if (state.phase == Phase.INSTALL && mManager.consumeInstallRequest()) {
            openInstaller();
            return;
        }

        Preference check = find(KEY_CHECK);
        check.setEnabled(!state.isBusy() && mSettings.isConfigured());
        check.setSummary(getCheckSummary(state));

        showUpdate(state);
        showProgress(state);
        find(KEY_CANCEL).setVisible(state.isBusy());

        Preference error = find(KEY_ERROR);
        error.setVisible(state.error != null);
        if (state.error != null) error.setSummary(getErrorText(state.error));
    }

    @NonNull
    private String getCheckSummary(@NonNull UpdateState state) {
        if (state.phase == Phase.CHECKING) return getString(R.string.updates_checking);
        if (!mSettings.isConfigured()) return getString(R.string.updates_check_summary_not_configured);
        if (state.phase != Phase.UP_TO_DATE) return getString(mSettings.getSource() == Source.GITHUB ?
            R.string.updates_check_summary_github : R.string.updates_check_summary_private);
        return state.rejectedReleases == 0 ? getString(R.string.updates_up_to_date) :
            getString(R.string.updates_up_to_date_rejected, state.rejectedReleases);
    }

    @NonNull
    private String getErrorText(@NonNull UpdateException error) {
        String text = getString(error.reason.getText());
        if (error.retryAtMillis <= 0) return text;
        return getString(R.string.updates_error_retry_at, text,
            DateFormat.getTimeFormat(requireContext()).format(new Date(error.retryAtMillis)));
    }

    private void showUpdate(@NonNull UpdateState state) {
        AvailableUpdate update = state.update;
        Preference available = find(KEY_AVAILABLE);
        Preference download = find(KEY_DOWNLOAD);
        Preference install = find(KEY_INSTALL);
        available.setVisible(update != null);
        download.setVisible(state.phase == Phase.AVAILABLE);
        install.setVisible(state.phase == Phase.READY);
        if (update == null) return;

        available.setTitle(getString(R.string.updates_available_title, update.manifest.releaseVersion));
        available.setSummary(getString(update.isPrerelease ? R.string.updates_available_summary_prerelease :
            R.string.updates_available_summary, update.manifest.versionCode));

        boolean canUpdate = mManager.getInstalledApp().isReleaseSigned();
        download.setEnabled(canUpdate);
        download.setSummary(canUpdate ?
            getString(R.string.updates_download_summary, formatSize(update.apk.size), update.apk.abi) :
            getString(R.string.updates_download_not_possible));
        install.setSummary(ApkInstaller.isAllowed(requireContext()) ?
            R.string.updates_install_summary : R.string.updates_install_summary_permission);
    }

    private void showProgress(@NonNull UpdateState state) {
        ProgressPreference progress = find(KEY_PROGRESS);
        boolean isDownloading = state.phase == Phase.DOWNLOADING && state.update != null;
        progress.setVisible(isDownloading || state.phase == Phase.VERIFYING);
        if (isDownloading) {
            int percent = (int) (state.downloadedBytes * 100 / state.update.apk.size);
            progress.setTitle(R.string.updates_downloading);
            progress.setSummary(getString(R.string.updates_download_progress,
                formatSize(state.downloadedBytes), formatSize(state.update.apk.size), percent));
            progress.setPercent(percent);
        } else {
            progress.setTitle(R.string.updates_verifying);
            progress.setSummary(R.string.updates_verifying_summary);
            progress.setIndeterminate();
        }
    }

    @NonNull
    private String formatSize(long bytes) {
        return Formatter.formatShortFileSize(requireContext(), bytes);
    }

    private void showReleaseNotes() {
        AvailableUpdate update = mManager.getState().update;
        if (update == null) return;
        ReportInfo notes = new ReportInfo(UserAction.RELEASE_NOTES.getName(),
            TermuxConstants.TERMUX_APP.TERMUX_SETTINGS_ACTIVITY_NAME,
            getString(R.string.updates_notes_title, update.manifest.releaseVersion));
        notes.setReportString(update.notes.trim().isEmpty() ? getString(R.string.updates_notes_empty) : update.notes);
        ReportActivity.startReportActivity(requireContext(), notes);
    }



    /** Ask for the permission first if it is missing, and then for a confirmation. */
    private void install() {
        Context context = requireContext();
        if (ApkInstaller.isAllowed(context)) {
            confirmInstall();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                mPermission.launch(ApkInstaller.createPermissionIntent(context));
            } catch (ActivityNotFoundException e) {
                mManager.onNotInstalled(Reason.PERMISSION, "No settings for unknown sources");
            }
        }
    }

    private void onPermissionResult() {
        // The result code is always the same.
        if (ApkInstaller.isAllowed(requireContext())) confirmInstall();
        else mManager.onNotInstalled(Reason.PERMISSION, "Not allowed to install apps");
    }

    private void confirmInstall() {
        UpdateState state = mManager.getState();
        FragmentManager fragmentManager = getParentFragmentManager();
        if (state.phase != Phase.READY || state.update == null || fragmentManager.isStateSaved() ||
            fragmentManager.findFragmentByTag(InstallUpdateDialogFragment.TAG) != null) return;
        InstallUpdateDialogFragment.newInstance(state.update.manifest.releaseVersion)
            .show(fragmentManager, InstallUpdateDialogFragment.TAG);
    }

    private void openInstaller() {
        try {
            mIsInstallerOpening = true;
            mInstaller.launch(ApkInstaller.createInstallIntent(requireContext(), mManager.getApkFile()));
        } catch (ActivityNotFoundException | SecurityException e) {
            mIsInstallerOpening = false;
            mManager.onNotInstalled(Reason.NO_INSTALLER, String.valueOf(e));
        }
    }

    private void onInstallerResult(@NonNull ActivityResult result) {
        // Android normally ends the process after a successful update, before there is a result. The result alone does not
        // show what is installed: RESULT_OK without a new version is reported as not completed by reconcileInstall().
        if (reconcileInstall() || result.getResultCode() == Activity.RESULT_OK) return;
        if (result.getResultCode() == Activity.RESULT_CANCELED) {
            mManager.onNotInstalled(Reason.INSTALL_CANCELLED, "Cancelled in the package installer");
        } else {
            Intent data = result.getData();
            mManager.onNotInstalled(Reason.INSTALL_FAILED, "Package installer result " +
                (data == null ? "unknown" : data.getIntExtra("android.intent.extra.INSTALL_RESULT", 0)));
        }
    }

}
