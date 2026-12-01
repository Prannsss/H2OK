package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorker;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

import java.util.Objects;

/** Thin WorkManager wrapper around {@link ScheduleOrderJob}: needs the network, retries on network trouble. */
@HiltWorker
public final class ScheduleOrderWorker extends Worker {

    /** After this many tries the run gives up until the next one is queued (the next app open or day). */
    static final int MAX_ATTEMPTS = 5;

    private final ScheduleOrderJob job;

    /**
     * Creates the worker; WorkManager does this through Hilt.
     *
     * @param context the application context
     * @param parameters the work parameters
     * @param job the job to run
     */
    @AssistedInject
    public ScheduleOrderWorker(@Assisted @NonNull Context context, @Assisted @NonNull WorkerParameters parameters,
            @NonNull ScheduleOrderJob job) {
        super(context, parameters);
        this.job = Objects.requireNonNull(job, "job");
    }

    @NonNull
    @Override
    public Result doWork() {
        ScheduleOrderJob.Report report = job.run();
        if (report.getOutcome() == ScheduleOrderJob.Outcome.RETRY && getRunAttemptCount() < MAX_ATTEMPTS) {
            return Result.retry();
        }
        return Result.success();
    }
}
