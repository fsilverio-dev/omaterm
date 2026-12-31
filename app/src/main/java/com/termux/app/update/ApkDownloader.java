package com.termux.app.update;

import androidx.annotation.NonNull;

import com.termux.app.update.UpdateException.Reason;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Downloads the APK that a {@link ReleaseSource} found. Must not be used on the main thread. */
final class ApkDownloader {

    interface ProgressListener {
        void onProgress(long downloadedBytes);
    }

    private final HttpClient mClient;

    ApkDownloader(@NonNull HttpClient client) {
        mClient = client;
    }

    /** Download the APK of {@code update}. An incomplete {@code file} can be left if this fails. */
    void download(@NonNull AvailableUpdate update, @NonNull File file, @NonNull ProgressListener listener,
                  @NonNull HttpRequests.Operation operation) throws UpdateException {
        long expectedSize = update.apk.size;
        try (HttpClient.Response response = new HttpRequests(mClient, update.followRedirects)
            .open(update.apkUrl, "application/octet-stream", Reason.SERVER, operation);
             InputStream input = HttpRequests.getBody(response)) {

            String length = response.getHeader("Content-Length");
            if (length != null && !length.trim().equals(String.valueOf(expectedSize)))
                throw new UpdateException(Reason.SIZE_MISMATCH, "The server sends " + length + " bytes, expected " + expectedSize);

            long downloaded = 0;
            byte[] buffer = new byte[64 * 1024];
            try (OutputStream output = new FileOutputStream(file)) {
                int count;
                while ((count = HttpRequests.read(input, buffer, operation)) != -1) {
                    downloaded += count;
                    if (downloaded > expectedSize)
                        throw new UpdateException(Reason.SIZE_MISMATCH, "The download is larger than " + expectedSize + " bytes");
                    output.write(buffer, 0, count);
                    listener.onProgress(downloaded);
                }
            }
            if (downloaded != expectedSize)
                throw new UpdateException(Reason.SIZE_MISMATCH, "Downloaded " + downloaded + " bytes, expected " + expectedSize);
        } catch (IOException e) {
            // Network errors are already converted, so only the file is left.
            throw new UpdateException(Reason.STORAGE, "Cannot write the download", e);
        }
    }

}
