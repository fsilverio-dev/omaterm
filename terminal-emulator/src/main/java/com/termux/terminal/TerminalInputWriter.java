package com.termux.terminal;

import java.io.IOException;
import java.io.OutputStream;

/** Drains the session input queue on its PTY writer thread. */
final class TerminalInputWriter {
    private TerminalInputWriter() {}

    static void drain(ByteQueue queue, OutputStream pty) throws IOException {
        byte[] buffer = new byte[4096];
        int count;
        // The queue lock is released before writing to the PTY.
        while ((count = queue.read(buffer, true)) != -1) {
            pty.write(buffer, 0, count);
        }
    }
}
