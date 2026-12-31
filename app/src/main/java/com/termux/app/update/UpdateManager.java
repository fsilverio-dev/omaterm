package com.termux.app.update;

import android.content.Context;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;

import com.termux.app.update.UpdateException.Reason;
import com.termux.app.update.UpdateState.Phase;
import com.termux.shared.logger.Logger;

import java.io.File;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Checks for, downloads and verifies updates of the app, each only when the user asks for it.
 *
 * It belongs to the process and not to an activity, so that a download continues when the settings are recreated.
 * Nothing keeps the process alive for it. The state is only used on the main thread, and jobs run one at a time on
 * another one.
 */
public final class UpdateManager {

    private static final String LOG_TAG = "UpdateManager";

    /** Below {@link Context#getCacheDir()}, and shared by the FileProvider with res/xml/update_file_paths.xml. */
    public static final String DIRECTORY_NAME = "updates";
    @VisibleForTesting
    public static final String APK_NAME = "omaterm-update.apk";
    private static final String PARTIAL_APK_NAME = "partial.apk";

    public interface Listener {
        @MainThread
        void onUpdateStateChanged(@NonNull UpdateState state);
    }

    @Nullable
    private static UpdateManager sInstance;

    private final InstalledApp mInstalledApp;
    private final ReleaseSource mReleases;
    private final ApkDownloader mDownloader;
    private final ApkInspector mInspector;
    private final InstallHandoff mHandoff;
    private final File mDirectory;
    private final Executor mWorker;
    private final Executor mMain;

    private final Set<Listener> mListeners = new CopyOnWriteArraySet<>();
    private UpdateState mState = UpdateState.of(Phase.IDLE);
    @Nullable
    private Job mJob;

    @MainThread
    @NonNull
    public static UpdateManager getInstance(@NonNull Context context) {
        if (sInstance == null) {
            Context appContext = context.getApplicationContext();
            ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
            worker.allowCoreThreadTimeOut(true);
            HttpClient client = new UrlConnectionHttpClient();
            sInstance = new UpdateManager(InstalledApp.read(appContext),
                new SelectedReleaseSource(new UpdateSettings(appContext), client), new ApkDownloader(client),
                new AndroidApkInspector(appContext), new InstallHandoff(appContext), new File(appContext.getCacheDir(), DIRECTORY_NAME),
                worker, ContextCompat.getMainExecutor(appContext));
        }
        return sInstance;
    }

    @VisibleForTesting
    public static void setInstance(@Nullable UpdateManager instance) {
        sInstance = instance;
    }

    @VisibleForTesting
    UpdateManager(@NonNull InstalledApp installedApp, @NonNull ReleaseSource releases, @NonNull ApkDownloader downloader,
                  @NonNull ApkInspector inspector, @NonNull InstallHandoff handoff, @NonNull File directory,
                  @NonNull Executor worker, @NonNull Executor main) {
        mInstalledApp = installedApp;
        mReleases = releases;
        mDownloader = downloader;
        mInspector = inspector;
        mHandoff = handoff;
        mDirectory = directory;
        mWorker = worker;
        mMain = main;
        // Left if the process was killed during a download. A complete APK is kept, and verified before it is used.
        mWorker.execute(() -> delete(getPartialApkFile()));
    }

    @NonNull
    public InstalledApp getInstalledApp() {
        return mInstalledApp;
    }

    @NonNull
    public UpdateState getState() {
        return mState;
    }

    /** The verified APK, for {@link Phase#INSTALL}. */
    @NonNull
    public File getApkFile() {
        return new File(mDirectory, APK_NAME);
    }

    @NonNull
    private File getPartialApkFile() {
        return new File(mDirectory, PARTIAL_APK_NAME);
    }

    /** Must be removed when the listener is stopped, since this outlives activities. */
    public void addListener(@NonNull Listener listener) {
        mListeners.add(listener);
    }

    public void removeListener(@NonNull Listener listener) {
        mListeners.remove(listener);
    }

    private void setState(@NonNull UpdateState state) {
        mState = state;
        for (Listener listener : mListeners) listener.onUpdateStateChanged(state);
    }



    @MainThread
    public void check() {
        if (mJob != null) return;
        start(UpdateState.of(Phase.CHECKING), mState.withError(null), job -> {
            ReleaseSource.CheckResult result = mReleases.findUpdate(mInstalledApp, job);
            if (result.update != null) return UpdateState.of(Phase.AVAILABLE, result.update);
            // For example the APK of the version that is installed now.
            delete(getApkFile());
            return UpdateState.upToDate(result.rejectedReleases);
        });
    }

    @MainThread
    public void download() {
        AvailableUpdate update = mState.update;
        if (mJob != null || update == null || mState.phase != Phase.AVAILABLE) return;
        if (!mInstalledApp.isReleaseSigned()) {
            setState(mState.withError(new UpdateException(Reason.INSTALLED_CERTIFICATE,
                "The installed app is signed with " + mInstalledApp.signers)));
            return;
        }
        start(UpdateState.downloading(update, 0), UpdateState.of(Phase.AVAILABLE, update), job -> download(update, job));
    }

    @NonNull
    private UpdateState download(@NonNull AvailableUpdate update, @NonNull Job job) throws UpdateException {
        File apk = getApkFile();
        if (apk.isFile() && isValid(apk, update)) return UpdateState.of(Phase.READY, update);
        delete(apk);

        File partialApk = getPartialApkFile();
        try {
            if (!mDirectory.isDirectory() && !mDirectory.mkdirs())
                throw new UpdateException(Reason.STORAGE, "Cannot create " + mDirectory);
            if (mDirectory.getUsableSpace() < update.apk.size)
                throw new UpdateException(Reason.STORAGE, "Not enough space for " + update.apk.size + " bytes");

            long[] lastPercent = {0};
            mDownloader.download(update, partialApk, downloadedBytes -> {
                long percent = downloadedBytes * 100 / update.apk.size;
                if (percent == lastPercent[0]) return;
                lastPercent[0] = percent;
                job.publish(UpdateState.downloading(update, downloadedBytes));
            }, job);

            job.publish(UpdateState.of(Phase.VERIFYING, update));
            ApkVerifier.verify(partialApk, update, mInstalledApp, mInspector);
            job.throwIfCancelled();
            if (!partialApk.renameTo(apk)) throw new UpdateException(Reason.STORAGE, "Cannot rename " + partialApk);
            return UpdateState.of(Phase.READY, update);
        } finally {
            // Does nothing after it was renamed.
            delete(partialApk);
        }
    }

    private boolean isValid(@NonNull File apk, @NonNull AvailableUpdate update) {
        try {
            ApkVerifier.verify(apk, update, mInstalledApp, mInspector);
            return true;
        } catch (UpdateException e) {
            Logger.logInfo(LOG_TAG, "Not using the existing APK: " + e.getMessage());
            return false;
        }
    }

    /** Stop the running job. Its files are deleted before the next one starts. */
    @MainThread
    public void cancel() {
        Job job = mJob;
        if (job == null) return;
        job.mIsCancelled = true;
        mJob = null;
        setState(job.mFallback);
    }

    /** Stop the running job and forget its results, since they are from the source that was selected before. */
    @MainThread
    public void onSourceChanged() {
        if (mJob != null) mJob.mIsCancelled = true;
        mJob = null;
        mHandoff.clear();
        setState(UpdateState.of(Phase.IDLE));
    }



    /**
     * Prepare the installation that the user confirmed. The APK is verified again, since terminal sessions have the
     * same user ID as the app, and could have changed it. {@link Phase#INSTALL} follows if it is still valid.
     */
    @MainThread
    public void requestInstall() {
        AvailableUpdate update = mState.update;
        if (mJob != null || update == null || mState.phase != Phase.READY) return;
        start(UpdateState.of(Phase.VERIFYING, update), UpdateState.of(Phase.AVAILABLE, update), job -> {
            boolean isValid = false;
            try {
                ApkVerifier.verify(getApkFile(), update, mInstalledApp, mInspector);
                isValid = true;
            } finally {
                if (!isValid) delete(getApkFile());
            }
            return UpdateState.of(Phase.INSTALL, update);
        });
    }

    /**
     * Returns {@code true} once for each {@link Phase#INSTALL}, so that the package installer is not opened twice. It
     * must be opened then, and {@link #reconcileInstall()} finds out later whether it installed the update.
     */
    @MainThread
    public boolean consumeInstallRequest() {
        AvailableUpdate update = mState.update;
        if (mState.phase != Phase.INSTALL || update == null) return false;
        mHandoff.begin(update.manifest.versionCode);
        setState(UpdateState.of(Phase.READY, update));
        return true;
    }

    /**
     * Compare the version that was handed to the package installer with the installed one. Should be called when the user
     * returns from the installer or to the app, since there may be no result of the installer.
     *
     * If it was not installed, this is shown as an error, and it can be tried again: with the same APK, or after a restart
     * of the process, by checking and downloading again, which uses the existing APK if it is still valid. The handoff is
     * kept until then, since the installer may still be running.
     *
     * @return Returns {@code true} if the update is installed. This is only reported once.
     */
    @MainThread
    public boolean reconcileInstall() {
        if (mJob != null || mState.phase == Phase.INSTALL) return false;
        switch (mHandoff.getOutcome()) {
            case INSTALLED:
                mHandoff.clear();
                mWorker.execute(() -> delete(getApkFile()));
                setState(UpdateState.of(Phase.IDLE));
                return true;
            case NOT_INSTALLED:
                setState(mState.withError(new UpdateException(Reason.INSTALL_INCOMPLETE,
                    "The installed version is still older than the one handed to the package installer")));
                return false;
            default:
                return false;
        }
    }

    /** Report why the update was not installed. It can be tried again with the same APK. */
    @MainThread
    public void onNotInstalled(@NonNull Reason reason, @NonNull String message) {
        Logger.logInfo(LOG_TAG, "Update not installed: " + message);
        mHandoff.clear();
        if (mState.phase == Phase.READY) setState(mState.withError(new UpdateException(reason, message)));
    }



    private interface Task {
        @NonNull
        UpdateState run(@NonNull Job job) throws UpdateException;
    }

    /** A running {@link Task}. Its results are ignored once it is not the current one. */
    private final class Job implements HttpRequests.Operation {

        private final UpdateState mFallback;
        private volatile boolean mIsCancelled;

        Job(@NonNull UpdateState fallback) {
            mFallback = fallback;
        }

        @Override
        public void throwIfCancelled() {
            if (mIsCancelled) throw new CancellationException();
        }

        void publish(@NonNull UpdateState state) {
            mMain.execute(() -> {
                if (mJob == this) setState(state);
            });
        }

        void finish(@NonNull UpdateState state) {
            mMain.execute(() -> {
                if (mJob != this) return;
                mJob = null;
                setState(state);
            });
        }

    }

    /** Run {@code task}, and use {@code fallback} if it is cancelled or fails. */
    private void start(@NonNull UpdateState running, @NonNull UpdateState fallback, @NonNull Task task) {
        // The user has continued after the last attempt to install, so it must not be reported again.
        mHandoff.clear();
        Job job = new Job(fallback);
        mJob = job;
        setState(running);
        mWorker.execute(() -> {
            UpdateState result;
            try {
                job.throwIfCancelled();
                result = task.run(job);
            } catch (CancellationException e) {
                result = fallback;
            } catch (UpdateException e) {
                Logger.logStackTraceWithMessage(LOG_TAG, e.reason + ": " + e.getMessage(), e);
                result = fallback.withError(e);
            } catch (RuntimeException e) {
                Logger.logStackTraceWithMessage(LOG_TAG, "Unexpected error", e);
                result = fallback.withError(new UpdateException(Reason.UNEXPECTED, String.valueOf(e), e));
            }
            job.finish(result);
        });
    }

    private static void delete(@NonNull File file) {
        if (file.exists() && !file.delete()) Logger.logError(LOG_TAG, "Cannot delete " + file);
    }

}
