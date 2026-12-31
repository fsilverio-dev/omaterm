package com.termux.app.update;

import androidx.annotation.NonNull;

/** A published release, and its APK for this device. */
public final class AvailableUpdate {

    @NonNull public final ReleaseManifest manifest;
    @NonNull public final ReleaseManifest.Apk apk;
    @NonNull final String apkUrl;
    /** Whether the server may redirect {@link #apkUrl}, also to another host. */
    final boolean followRedirects;
    /** The release notes in markdown. Can be empty. */
    @NonNull public final String notes;
    public final boolean isPrerelease;

    AvailableUpdate(@NonNull ReleaseManifest manifest, @NonNull ReleaseManifest.Apk apk, @NonNull String apkUrl,
                    boolean followRedirects, @NonNull String notes, boolean isPrerelease) {
        this.manifest = manifest;
        this.apk = apk;
        this.apkUrl = apkUrl;
        this.followRedirects = followRedirects;
        this.notes = notes;
        this.isPrerelease = isPrerelease;
    }

}
