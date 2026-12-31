package com.termux.app.update;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.termux.R;

/** Why a check, download or installation did not succeed. The message is for the log, and the reason for users. */
public final class UpdateException extends Exception {

    public enum Reason {
        // Network
        OFFLINE(R.string.update_error_offline),
        TIMEOUT(R.string.update_error_timeout),
        RATE_LIMITED(R.string.update_error_rate_limited),
        SERVER(R.string.update_error_server),
        NETWORK(R.string.update_error_network),
        INVALID_RESPONSE(R.string.update_error_invalid_response),

        // Private server
        NOT_CONFIGURED(R.string.update_error_not_configured),
        MISSING_INDEX(R.string.update_error_missing_index),
        INVALID_INDEX(R.string.update_error_invalid_index),

        // Manifest and download
        INVALID_MANIFEST(R.string.update_error_invalid_manifest),
        STORAGE(R.string.update_error_storage),
        SIZE_MISMATCH(R.string.update_error_size),
        CHECKSUM_MISMATCH(R.string.update_error_checksum),

        // APK
        INVALID_APK(R.string.update_error_invalid_apk),
        PACKAGE_MISMATCH(R.string.update_error_package),
        CERTIFICATE_MISMATCH(R.string.update_error_certificate),
        NOT_NEWER(R.string.update_error_not_newer),
        METADATA_MISMATCH(R.string.update_error_metadata),
        VARIANT_MISMATCH(R.string.update_error_variant),

        // Installation
        INSTALLED_CERTIFICATE(R.string.update_error_installed_certificate),
        PERMISSION(R.string.update_error_permission),
        INSTALL_CANCELLED(R.string.update_error_install_cancelled),
        INSTALL_FAILED(R.string.update_error_install_failed),
        INSTALL_INCOMPLETE(R.string.update_error_install_incomplete),
        NO_INSTALLER(R.string.update_error_no_installer),

        UNEXPECTED(R.string.update_error_unexpected);

        @StringRes
        private final int mText;

        Reason(@StringRes int text) {
            mText = text;
        }

        @StringRes
        public int getText() {
            return mText;
        }
    }

    @NonNull
    public final Reason reason;

    /** When the server accepts requests again, in milliseconds since the epoch, or {@code 0} if it is not known. */
    public final long retryAtMillis;

    public UpdateException(@NonNull Reason reason, @NonNull String message) {
        this(reason, message, null, 0);
    }

    public UpdateException(@NonNull Reason reason, @NonNull String message, @Nullable Throwable cause) {
        this(reason, message, cause, 0);
    }

    public UpdateException(@NonNull Reason reason, @NonNull String message, @Nullable Throwable cause, long retryAtMillis) {
        super(message, cause);
        this.reason = reason;
        this.retryAtMillis = retryAtMillis;
    }

}
