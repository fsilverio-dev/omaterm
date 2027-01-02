package com.termux.terminal;

/** A circular byte buffer allowing multiple producers and one consumer thread. */
final class ByteQueue {

    private final int mCapacity;
    private byte[] mBuffer;
    private int mHead;
    private int mStoredBytes;
    private boolean mOpen = true;

    public ByteQueue(int size) {
        mCapacity = size;
    }

    /** Cancel pending bytes and report whether this call closed the queue. */
    public synchronized boolean close() {
        if (!mOpen) return false;
        mOpen = false;
        mStoredBytes = 0;
        mBuffer = null;
        notifyAll();
        return true;
    }

    public synchronized int read(byte[] buffer, boolean block) {
        while (mStoredBytes == 0 && mOpen) {
            if (block) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    // Ignore.
                }
            } else {
                return 0;
            }
        }
        if (!mOpen) return -1;

        int totalRead = 0;
        int bufferLength = mCapacity;
        boolean wasFull = bufferLength == mStoredBytes;
        int length = buffer.length;
        int offset = 0;
        while (length > 0 && mStoredBytes > 0) {
            int oneRun = Math.min(bufferLength - mHead, mStoredBytes);
            int bytesToCopy = Math.min(length, oneRun);
            System.arraycopy(mBuffer, mHead, buffer, offset, bytesToCopy);
            mHead += bytesToCopy;
            if (mHead >= bufferLength) mHead = 0;
            mStoredBytes -= bytesToCopy;
            length -= bytesToCopy;
            offset += bytesToCopy;
            totalRead += bytesToCopy;
        }
        if (wasFull) notify();
        return totalRead;
    }

    /**
     * Attempt to write the specified portion of the provided buffer to the queue.
     * <p/>
     * Returns whether the output was totally written, false if it was closed before.
     */
    public boolean write(byte[] buffer, int offset, int lengthToWrite) {
        if (lengthToWrite + offset > buffer.length) {
            throw new IllegalArgumentException("length + offset > buffer.length");
        } else if (lengthToWrite <= 0) {
            throw new IllegalArgumentException("length <= 0");
        }

        final int bufferLength = mCapacity;

        synchronized (this) {
            while (lengthToWrite > 0) {
                while (bufferLength == mStoredBytes && mOpen) {
                    try {
                        wait();
                    } catch (InterruptedException e) {
                        // Ignore.
                    }
                }
                if (!mOpen) return false;
                int count = Math.min(lengthToWrite, bufferLength - mStoredBytes);
                enqueue(buffer, offset, count);
                offset += count;
                lengthToWrite -= count;
            }
        }
        return true;
    }

    /** Offer all bytes without waiting for the consumer, or leave the queue unchanged. */
    synchronized boolean offer(byte[] buffer, int offset, int count) {
        return offer(buffer, offset, count, mCapacity);
    }

    synchronized boolean offer(byte[] buffer, int offset, int count, int limit) {
        if (!mOpen || count > limit - mStoredBytes) return false;
        if (count > 0) enqueue(buffer, offset, count);
        return true;
    }

    private void enqueue(byte[] buffer, int offset, int count) {
        if (mBuffer == null) mBuffer = new byte[mCapacity];
        int tail = (mHead + mStoredBytes) % mCapacity;
        int first = Math.min(count, mCapacity - tail);
        System.arraycopy(buffer, offset, mBuffer, tail, first);
        System.arraycopy(buffer, offset + first, mBuffer, 0, count - first);
        boolean wasEmpty = mStoredBytes == 0;
        mStoredBytes += count;
        if (wasEmpty) notifyAll();
    }
}
