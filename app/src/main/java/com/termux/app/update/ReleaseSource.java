package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Finds releases. {@link ApkDownloader} downloads them, and is the same for all sources. */
interface ReleaseSource {

    /** Find the newest release that can update {@code app}. Must not be used on the main thread. */
    @NonNull
    CheckResult findUpdate(@NonNull InstalledApp app, @NonNull HttpRequests.Operation operation) throws UpdateException;

    final class CheckResult {
        /** The newest release that can be installed, or {@code null} if there is none. */
        @Nullable final AvailableUpdate update;
        /** The number of releases that were ignored because their manifest is not valid or not supported. */
        final int rejectedReleases;

        CheckResult(@Nullable AvailableUpdate update, int rejectedReleases) {
            this.update = update;
            this.rejectedReleases = rejectedReleases;
        }
    }

}
