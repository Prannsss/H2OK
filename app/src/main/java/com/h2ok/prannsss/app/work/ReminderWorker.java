package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.hilt.work.HiltWorker;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

import java.time.Instant;
import java.util.Objects;

/**
 * Thin WorkManager wrapper around {@link ReminderJob}. Without input it plans the next reminder; with
 * {@link #KEY_FIRE_AT_MILLIS} it is the queued run that shows it.
 */
@HiltWorker
public final class ReminderWorker extends Worker {

    /** Input: the moment (epoch milliseconds) the queued run was due. */
    public static final String KEY_FIRE_AT_MILLIS = "fireAtMillis";

    private static final long ABSENT = Long.MIN_VALUE;
    private static final int MAX_ATTEMPTS = 5;

    private final ReminderJob job;

    /**
     * Creates the worker; WorkManager does this through Hilt.
     *
     * @param context the application context
     * @param parameters the work parameters
     * @param job the job to run
     */
    @AssistedInject
    public ReminderWorker(@Assisted @NonNull Context context, @Assisted @NonNull WorkerParameters parameters,
            @NonNull ReminderJob job) {
        super(context, parameters);
        this.job = Objects.requireNonNull(job, "job");
    }

    /**
     * Builds the input of a run that shows the reminders due at a moment.
     *
     * @param fireAt the due moment, required
     * @return the input data
     */
    @NonNull
    static Data fireInput(@NonNull Instant fireAt) {
        return new Data.Builder().putLong(KEY_FIRE_AT_MILLIS, Objects.requireNonNull(fireAt, "fireAt").toEpochMilli())
                .build();
    }

    @NonNull
    @Override
    public Result doWork() {
        long millis = getInputData().getLong(KEY_FIRE_AT_MILLIS, ABSENT);
        @Nullable Instant fireAt = millis == ABSENT ? null : Instant.ofEpochMilli(millis);
        ReminderJob.Outcome outcome = job.run(fireAt);
        if (outcome == ReminderJob.Outcome.RETRY && getRunAttemptCount() < MAX_ATTEMPTS) {
            return Result.retry();
        }
        return Result.success();
    }
}
