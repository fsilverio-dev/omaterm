package com.termux.app.terminal;

import androidx.annotation.NonNull;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Checks that ssh works by running {@code ssh -V}, since an executable file can still fail to start, for example if a
 * library that it was built for is missing. Blocks, so it must not be called on the main thread.
 */
final class SshHealth {

    static final long TIMEOUT_MILLIS = 10000;
    private static final int MAX_DIAGNOSTICS_LENGTH = 1000;

    enum Status {
        HEALTHY,
        /** There is no ssh. */
        MISSING,
        /** There is one, but it does not work. */
        BROKEN,
        /** It did not finish in time, or was stopped. Nothing is known about it. */
        INCONCLUSIVE
    }

    static final class Result {
        @NonNull final Status status;
        /** The output of ssh or of the linker. */
        @NonNull final String diagnostics;

        Result(@NonNull Status status, @NonNull String diagnostics) {
            this.status = status;
            this.diagnostics = diagnostics;
        }

        /** Whether the linker could not load a matching OpenSSL, which is a different package than openssh. */
        boolean isOpenSslMismatch() {
            return status == Status.BROKEN && diagnostics.contains("CANNOT LINK EXECUTABLE") &&
                (diagnostics.contains("libcrypto") || diagnostics.contains("libssl"));
        }
    }

    private SshHealth() {}

    /** Check {@code ssh} with the {@code environment} that sessions are started with. */
    @NonNull
    static Result check(@NonNull File ssh, @NonNull Map<String, String> environment, long timeoutMillis) {
        if (!ssh.exists()) return new Result(Status.MISSING, "");
        if (!WattsCommand.isRunnable(ssh)) return new Result(Status.BROKEN, ssh.getPath() + " is not an executable file");

        ProcessBuilder builder = new ProcessBuilder(ssh.getPath(), "-V").redirectErrorStream(true);
        builder.environment().clear();
        // ProcessBuilder does not accept null values.
        for (Map.Entry<String, String> variable : environment.entrySet())
            if (variable.getValue() != null) builder.environment().put(variable.getKey(), variable.getValue());

        Process process = null;
        try {
            process = builder.start();
            process.getOutputStream().close();

            // Read while waiting, so that a process with much output does not block.
            InputStream in = process.getInputStream();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Thread reader = startThread(() -> {
                byte[] buffer = new byte[512];
                try {
                    for (int length; (length = in.read(buffer)) != -1; ) {
                        synchronized (output) {
                            if (output.size() < MAX_DIAGNOSTICS_LENGTH) output.write(buffer, 0, length);
                        }
                    }
                } catch (IOException e) {
                    // The process was stopped.
                }
            });

            Process started = process;
            Thread waiter = startThread(() -> {
                try {
                    started.waitFor();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });

            // Process.waitFor() with a timeout needs Android 8.
            waiter.join(timeoutMillis);
            if (waiter.isAlive()) return new Result(Status.INCONCLUSIVE, "");
            reader.join(1000);

            synchronized (output) {
                return classify(process.exitValue(), new String(output.toByteArray(), StandardCharsets.UTF_8).trim());
            }
        } catch (IOException e) {
            return new Result(Status.BROKEN, String.valueOf(e.getMessage()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Status.INCONCLUSIVE, "");
        } finally {
            // Also stops it after a timeout.
            if (process != null) process.destroy();
        }
    }

    @NonNull
    static Result classify(int exitCode, @NonNull String output) {
        if (exitCode == 0) return new Result(Status.HEALTHY, output);
        // Stopped by SIGKILL or SIGTERM, like if the system needs memory.
        if (exitCode == 137 || exitCode == 143) return new Result(Status.INCONCLUSIVE, output);
        return new Result(Status.BROKEN, output.isEmpty() ? "Exit status " + exitCode : output);
    }

    private static Thread startThread(Runnable runnable) {
        Thread thread = new Thread(runnable, "ssh-check");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

}
