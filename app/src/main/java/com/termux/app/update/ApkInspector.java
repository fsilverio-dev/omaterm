package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Set;

/** Reads what an APK file really contains, regardless of what its release claims. */
public interface ApkInspector {

    /** Returns {@code null} if Android cannot parse the APK, or its signature is not valid. */
    @Nullable
    ApkInfo inspect(@NonNull File apk) throws IOException;

    final class ApkInfo {

        @NonNull public final String packageName;
        public final long versionCode;
        /** The Termux compatibility version. */
        @Nullable public final String versionName;
        @Nullable public final String releaseVersion;
        @Nullable public final String variant;
        public final boolean isDebuggable;
        /** The SHA-256 digests of the certificates that signed it. */
        @NonNull public final Set<String> signers;
        /** The ABIs that it has native libraries for. */
        @NonNull public final Set<String> abis;

        public ApkInfo(@NonNull String packageName, long versionCode, @Nullable String versionName,
                       @Nullable String releaseVersion, @Nullable String variant, boolean isDebuggable,
                       @NonNull Set<String> signers, @NonNull Set<String> abis) {
            this.packageName = packageName;
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.releaseVersion = releaseVersion;
            this.variant = variant;
            this.isDebuggable = isDebuggable;
            this.signers = signers;
            this.abis = abis;
        }

    }

}
