package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** An immutable snapshot of the updater. */
public final class UpdateState {

    public enum Phase {
        /** Not checked yet, or the first check failed. */
        IDLE,
        CHECKING,
        UP_TO_DATE,
        /** {@link #update} can be downloaded. */
        AVAILABLE,
        DOWNLOADING,
        VERIFYING,
        /** The APK is downloaded and verified. */
        READY,
        /** The user confirmed, the APK is verified again, and the package installer should be opened. */
        INSTALL
    }

    @NonNull public final Phase phase;
    /** Set for all phases from {@link Phase#AVAILABLE}. */
    @Nullable public final AvailableUpdate update;
    public final long downloadedBytes;
    /** Releases that were ignored by the last check since their manifest is not valid or not supported. */
    public final int rejectedReleases;
    /** Why the last action did not succeed. */
    @Nullable public final UpdateException error;

    private UpdateState(@NonNull Phase phase, @Nullable AvailableUpdate update, long downloadedBytes,
                        int rejectedReleases, @Nullable UpdateException error) {
        this.phase = phase;
        this.update = update;
        this.downloadedBytes = downloadedBytes;
        this.rejectedReleases = rejectedReleases;
        this.error = error;
    }

    @NonNull
    static UpdateState of(@NonNull Phase phase) {
        return new UpdateState(phase, null, 0, 0, null);
    }

    @NonNull
    static UpdateState of(@NonNull Phase phase, @NonNull AvailableUpdate update) {
        return new UpdateState(phase, update, 0, 0, null);
    }

    @NonNull
    static UpdateState upToDate(int rejectedReleases) {
        return new UpdateState(Phase.UP_TO_DATE, null, 0, rejectedReleases, null);
    }

    @NonNull
    static UpdateState downloading(@NonNull AvailableUpdate update, long downloadedBytes) {
        return new UpdateState(Phase.DOWNLOADING, update, downloadedBytes, 0, null);
    }

    @NonNull
    UpdateState withError(@Nullable UpdateException error) {
        return new UpdateState(phase, update, downloadedBytes, rejectedReleases, error);
    }

    /** Whether something is running that can be cancelled. */
    public boolean isBusy() {
        return phase == Phase.CHECKING || phase == Phase.DOWNLOADING || phase == Phase.VERIFYING;
    }

}
