package com.termux.app.update;

import androidx.annotation.NonNull;

import com.termux.app.update.UpdateException.Reason;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Set;

/** Decides whether a downloaded APK may be offered for installation. Android checks the signature again after that. */
final class ApkVerifier {

    private ApkVerifier() {}

    static void verify(@NonNull File file, @NonNull AvailableUpdate update, @NonNull InstalledApp app,
                       @NonNull ApkInspector inspector) throws UpdateException {
        ReleaseManifest manifest = update.manifest;
        ReleaseManifest.Apk apk = update.apk;

        ApkInspector.ApkInfo info;
        try {
            require(file.length() == apk.size, Reason.SIZE_MISMATCH, "size", file.length(), apk.size);
            String sha256 = Digests.sha256(file);
            require(sha256.equals(apk.sha256), Reason.CHECKSUM_MISMATCH, "SHA-256", sha256, apk.sha256);
            info = inspector.inspect(file);
        } catch (IOException e) {
            throw new UpdateException(Reason.INVALID_APK, "Cannot read the APK", e);
        }
        if (info == null) throw new UpdateException(Reason.INVALID_APK, "Android cannot parse the APK");

        require(info.packageName.equals(ReleaseManifest.APPLICATION_ID) && info.packageName.equals(app.packageName),
            Reason.PACKAGE_MISMATCH, "package", info.packageName, app.packageName);

        // Both are required, since the pinned certificate does not show what Android accepts as an update, and the
        // installed one could be the public test key.
        require(!info.signers.isEmpty() && info.signers.equals(app.signers),
            Reason.CERTIFICATE_MISMATCH, "certificate", info.signers, app.signers);
        Set<String> pinned = Collections.singleton(app.pinnedCertificate);
        require(info.signers.equals(pinned), Reason.CERTIFICATE_MISMATCH, "certificate", info.signers, pinned);

        require(info.versionCode > app.versionCode,
            Reason.NOT_NEWER, "versionCode", info.versionCode, "more than " + app.versionCode);
        requireMetadata("versionCode", info.versionCode, manifest.versionCode);
        requireMetadata("versionName", info.versionName, manifest.termuxVersionName);
        requireMetadata("OmaTerm version", info.releaseVersion, manifest.releaseVersion);
        requireMetadata("debuggable", info.isDebuggable, false);
        requireMetadata("ABIs", info.abis, ReleaseManifest.ABI_UNIVERSAL.equals(apk.abi) ?
            ReleaseManifest.ABIS : Collections.singleton(apk.abi));

        require(app.variant.equals(info.variant) && app.variant.equals(apk.variant),
            Reason.VARIANT_MISMATCH, "bootstrap variant", info.variant, app.variant);
    }

    private static void requireMetadata(String name, Object actual, Object expected) throws UpdateException {
        require(expected.equals(actual), Reason.METADATA_MISMATCH, name, actual, expected);
    }

    private static void require(boolean condition, Reason reason, String name, Object actual, Object expected) throws UpdateException {
        if (!condition)
            throw new UpdateException(reason, "The " + name + " of the APK is " + actual + ", expected " + expected);
    }

}
