package com.termux.app.chatgpt;

import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;

/**
 * Prevents that repeated taps open several tabs. It is active from a launch until the user returns to the activity, or
 * the activity is destroyed. If the browser never covers the activity, it ends after a timeout.
 */
final class LaunchGuard implements LifecycleEventObserver {

    @VisibleForTesting
    static final long TIMEOUT_MILLIS = 5000;

    @Nullable
    private Lifecycle mLifecycle;
    private boolean mIsPaused;
    private long mStartMillis;

    boolean isActive() {
        return mLifecycle != null && (mIsPaused || SystemClock.elapsedRealtime() - mStartMillis < TIMEOUT_MILLIS);
    }

    void start(@NonNull LifecycleOwner owner) {
        release();
        mIsPaused = false;
        mStartMillis = SystemClock.elapsedRealtime();
        mLifecycle = owner.getLifecycle();
        mLifecycle.addObserver(this);
    }

    void release() {
        if (mLifecycle != null) mLifecycle.removeObserver(this);
        mLifecycle = null;
    }

    @Override
    public void onStateChanged(@NonNull LifecycleOwner source, @NonNull Lifecycle.Event event) {
        // The events up to the current state are also received when the observer is added, so a resume only counts
        // after a pause.
        if (event == Lifecycle.Event.ON_PAUSE)
            mIsPaused = true;
        else if (event == Lifecycle.Event.ON_DESTROY || (event == Lifecycle.Event.ON_RESUME && mIsPaused))
            release();
    }

}
