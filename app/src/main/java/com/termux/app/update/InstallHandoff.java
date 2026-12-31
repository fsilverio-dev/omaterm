package com.termux.app.update;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.termux.shared.android.PackageUtils;

/**
 * Remembers which version was handed to the package installer, until it is known whether it was installed. It is stored,
 * since Android ends the process to install an update, and may never deliver a result. Only the version that Android
 * reports as installed decides whether it succeeded.
 */
class InstallHandoff {

    enum Outcome {
        /** Nothing was handed over. */
        NONE,
        INSTALLED,
        /** The older version is still installed. The installer was closed or failed, or may still be running. */
        NOT_INSTALLED
    }

    @VisibleForTesting
    static final String KEY_VERSION_CODE = "handoff_version_code";

    private final Context mContext;
    private final SharedPreferences mPreferences;

    InstallHandoff(@NonNull Context context) {
        mContext = context.getApplicationContext();
        mPreferences = mContext.getSharedPreferences(UpdateSettings.PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    /** Written immediately, since the process may be ended right after this. */
    @SuppressLint("ApplySharedPref")
    void begin(long versionCode) {
        mPreferences.edit().putLong(KEY_VERSION_CODE, versionCode).commit();
    }

    void clear() {
        if (mPreferences.contains(KEY_VERSION_CODE)) mPreferences.edit().remove(KEY_VERSION_CODE).apply();
    }

    @NonNull
    Outcome getOutcome() {
        long expected = mPreferences.getLong(KEY_VERSION_CODE, 0);
        if (expected <= 0) return Outcome.NONE;
        Integer installed = getInstalledVersionCode();
        return installed != null && installed >= expected ? Outcome.INSTALLED : Outcome.NOT_INSTALLED;
    }

    /** Not from BuildConfig, which only has the version of the running code. */
    @Nullable
    @VisibleForTesting
    Integer getInstalledVersionCode() {
        return PackageUtils.getVersionCodeForPackage(mContext);
    }

}
