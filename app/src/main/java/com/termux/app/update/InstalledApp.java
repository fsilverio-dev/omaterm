package com.termux.app.update;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.BuildConfig;
import com.termux.shared.android.PackageUtils;

import java.io.File;
import java.util.Collections;
import java.util.Set;

/** What is installed, which an update must match. */
public final class InstalledApp {

    @NonNull public final String packageName;
    public final long versionCode;
    @NonNull public final String releaseVersion;
    /** The bootstrap variant. An update does not replace the bootstrap, so it must not change. */
    @NonNull public final String variant;
    /** The ABI that the app runs with, and so also that of the packages in {@code $PREFIX}. */
    @NonNull public final String abi;
    /** Whether Android would also choose {@link #abi} when installing a universal APK. */
    public final boolean isAbiPreferred;
    public final int sdk;
    /** The SHA-256 digests of the certificates that signed the app. */
    @NonNull public final Set<String> signers;
    /** The digest of the release certificate, or empty if this build has none. */
    @NonNull public final String pinnedCertificate;

    @VisibleForTesting
    public InstalledApp(@NonNull String packageName, long versionCode, @NonNull String releaseVersion,
                        @NonNull String variant, @NonNull String abi, boolean isAbiPreferred, int sdk,
                        @NonNull Set<String> signers, @NonNull String pinnedCertificate) {
        this.packageName = packageName;
        this.versionCode = versionCode;
        this.releaseVersion = releaseVersion;
        this.variant = variant;
        this.abi = abi;
        this.isAbiPreferred = isAbiPreferred;
        this.sdk = sdk;
        this.signers = signers;
        this.pinnedCertificate = pinnedCertificate;
    }

    @NonNull
    static InstalledApp read(@NonNull Context context) {
        PackageInfo info = PackageUtils.getPackageInfoForPackage(context, AndroidApkInspector.getSignatureFlags());
        Set<String> signers = info == null ? Collections.emptySet() : AndroidApkInspector.getSigners(info);

        String preferredAbi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        String abi = getAbi(context.getApplicationInfo().nativeLibraryDir);
        if (abi == null) abi = preferredAbi;

        return new InstalledApp(context.getPackageName(), BuildConfig.VERSION_CODE, BuildConfig.OMATERM_VERSION_NAME,
            BuildConfig.TERMUX_PACKAGE_VARIANT, abi, abi.equals(preferredAbi), Build.VERSION.SDK_INT, signers,
            BuildConfig.OMATERM_SIGNING_CERTIFICATE_SHA256);
    }

    /** Get the ABI for a directory like {@code /data/app/com.termux/lib/arm64}, which Android names by instruction set. */
    @Nullable
    @VisibleForTesting
    static String getAbi(@Nullable String nativeLibraryDir) {
        if (nativeLibraryDir == null) return null;
        switch (new File(nativeLibraryDir).getName()) {
            case "arm64": return "arm64-v8a";
            case "arm": return "armeabi-v7a";
            case "x86_64": return "x86_64";
            case "x86": return "x86";
            default: return null;
        }
    }

    /** Whether it is signed with the release certificate. Android would reject a release as an update otherwise. */
    public boolean isReleaseSigned() {
        return signers.equals(Collections.singleton(pinnedCertificate));
    }

}
