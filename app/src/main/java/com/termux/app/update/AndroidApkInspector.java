package com.termux.app.update;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.pm.PackageInfoCompat;

import java.io.File;
import java.io.IOException;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Inspects APKs with the {@link PackageManager}, which also verifies their signature when asked for the certificates. */
final class AndroidApkInspector implements ApkInspector {

    private static final Pattern NATIVE_LIBRARY = Pattern.compile("lib/([^/]+)/.+");

    private final Context mContext;

    AndroidApkInspector(@NonNull Context context) {
        mContext = context.getApplicationContext();
    }

    @Nullable
    @Override
    public ApkInfo inspect(@NonNull File apk) throws IOException {
        PackageInfo info = mContext.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),
            PackageManager.GET_META_DATA | getSignatureFlags());
        if (info == null || info.packageName == null || info.applicationInfo == null) return null;

        Bundle metaData = info.applicationInfo.metaData;
        return new ApkInfo(info.packageName, PackageInfoCompat.getLongVersionCode(info), info.versionName,
            getString(metaData, "com.termux.OMATERM_VERSION_NAME"),
            getString(metaData, "com.termux.OMATERM_PACKAGE_VARIANT"),
            (info.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            getSigners(info), readAbis(apk));
    }

    @Nullable
    private static String getString(@Nullable Bundle metaData, @NonNull String key) {
        return metaData == null ? null : metaData.getString(key);
    }

    /**
     * {@link PackageManager#GET_SIGNATURES} is the only one before Android 9. It is also needed on Android 9 itself,
     * which does not collect the certificates of an APK file for {@link PackageManager#GET_SIGNING_CERTIFICATES} alone.
     */
    @SuppressLint("PackageManagerGetSignatures")
    @SuppressWarnings("deprecation")
    static int getSignatureFlags() {
        int flags = PackageManager.GET_SIGNATURES;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) flags |= PackageManager.GET_SIGNING_CERTIFICATES;
        return flags;
    }

    /** Get the SHA-256 digests of all current signers. */
    @SuppressWarnings("deprecation")
    @NonNull
    static Set<String> getSigners(@NonNull PackageInfo info) {
        Signature[] signatures = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && info.signingInfo != null)
            signatures = info.signingInfo.getApkContentsSigners();
        if (signatures == null || signatures.length == 0) signatures = info.signatures;

        Set<String> digests = new HashSet<>();
        if (signatures != null) {
            for (Signature signature : signatures)
                digests.add(Digests.toHex(Digests.newSha256().digest(signature.toByteArray())));
        }
        return digests;
    }

    @VisibleForTesting
    @NonNull
    static Set<String> readAbis(@NonNull File apk) throws IOException {
        Set<String> abis = new HashSet<>();
        try (ZipFile zip = new ZipFile(apk)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                Matcher matcher = NATIVE_LIBRARY.matcher(entries.nextElement().getName());
                if (matcher.matches()) abis.add(matcher.group(1));
            }
        }
        return abis;
    }

}
