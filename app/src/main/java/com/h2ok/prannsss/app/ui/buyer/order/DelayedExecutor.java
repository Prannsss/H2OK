package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;

/** Runs a task on the main thread after a delay; a seam so tests can run the task by hand. */
public interface DelayedExecutor {

    /** A scheduled task that can still be called off. */
    @FunctionalInterface
    interface Cancellable {
        /** Calls the task off if it has not run yet. */
        void cancel();
    }

    /**
     * Schedules a task.
     *
     * @param task what to run
     * @param delayMillis how long to wait first
     * @return a handle to call the task off
     */
    @NonNull
    Cancellable postDelayed(@NonNull Runnable task, long delayMillis);
}
