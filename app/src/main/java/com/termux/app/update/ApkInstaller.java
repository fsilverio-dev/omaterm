package com.termux.app.update;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.content.FileProvider;

import java.io.File;

/** Creates the intents for the package installer of Android, which asks the user before it installs anything. */
public final class ApkInstaller {

    private ApkInstaller() {}

    /** Whether the user allowed this app to install others. Before Android 8, the installer itself asks for it. */
    public static boolean isAllowed(@NonNull Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.getPackageManager().canRequestPackageInstalls();
    }

    @RequiresApi(Build.VERSION_CODES.O)
    @NonNull
    public static Intent createPermissionIntent(@NonNull Context context) {
        return new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.fromParts("package", context.getPackageName(), null));
    }

    /** Must be started for a result, which is {@link android.app.Activity#RESULT_CANCELED} if the user declines. */
    @SuppressWarnings("deprecation") // The replacement needs a broadcast receiver, and does not use a content URI
    @SuppressLint({"SetWorldReadable", "SetWorldExecutable"})
    @NonNull
    public static Intent createInstallIntent(@NonNull Context context, @NonNull File apk) {
        Intent intent = new Intent(Intent.ACTION_INSTALL_PACKAGE).putExtra(Intent.EXTRA_RETURN_RESULT, true);
        Uri uri;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // Only grants reading this file, and only to the installer.
            uri = FileProvider.getUriForFile(context, context.getPackageName() + ".updates", apk);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            // The installer of these versions does not support content URIs, so it has to open the file itself.
            File directory = apk.getParentFile();
            if (directory != null) directory.setExecutable(true, false);
            apk.setReadable(true, false);
            uri = Uri.fromFile(apk);
        }
        return intent.setDataAndType(uri, "application/vnd.android.package-archive");
    }

}
