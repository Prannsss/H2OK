package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorker;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

import java.util.Objects;

/**
 * Thin WorkManager wrapper around {@link MaintenanceReminderJob}: retries a few times when the data was
 * not readable, then gives up for today but still queues tomorrow's reminder so the chain never breaks.
 */
@HiltWorker
public final class MaintenanceReminderWorker extends Worker {

    /** After this many tries the run gives up until the next reminder. */
    static final int MAX_ATTEMPTS = 3;

    private final MaintenanceReminderJob job;

    /**
     * Creates the worker; WorkManager does this through Hilt.
     *
     * @param context the application context
     * @param parameters the work parameters
     * @param job the job to run
     */
    @AssistedInject
    public MaintenanceReminderWorker(@Assisted @NonNull Context context,
            @Assisted @NonNull WorkerParameters parameters, @NonNull MaintenanceReminderJob job) {
        super(context, parameters);
        this.job = Objects.requireNonNull(job, "job");
    }

    @NonNull
    @Override
    public Result doWork() {
        if (job.run() == MaintenanceReminderJob.Outcome.RETRY) {
            if (getRunAttemptCount() < MAX_ATTEMPTS) {
                return Result.retry();
            }
            job.scheduleTomorrow();
        }
        return Result.success();
    }
}
