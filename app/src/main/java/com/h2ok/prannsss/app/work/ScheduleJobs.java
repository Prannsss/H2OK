package com.h2ok.prannsss.app.work;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Entry point for screens: call {@link #runNow} after a schedule is saved, paused, resumed or skipped
 * so the scheduled orders and the reminders catch up at once instead of at the next daily run.
 */
public final class ScheduleJobs {

    private static final String TAG = "ScheduleJobs";

    private ScheduleJobs() {
    }

    /**
     * Queues a one-time order run and a fresh reminder plan. Returns at once; the work happens in
     * the background. When WorkManager has not been set up (only in unit tests that do not set it
     * up) nothing is queued and a warning is logged.
     *
     * @param context any context, required
     */
    public static void runNow(@NonNull Context context) {
        Objects.requireNonNull(context, "context");
        try {
            new WorkManagerJobScheduler(context).runNow();
        } catch (IllegalStateException e) {
            Log.w(TAG, "WorkManager is not initialized; schedule jobs were not queued", e);
        }
    }
}
