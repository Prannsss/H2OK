package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorker;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

import java.util.Objects;

/** Thin WorkManager wrapper around {@link LowStockJob}: retries a few times when the data was not readable. */
@HiltWorker
public final class LowStockWorker extends Worker {

    /** After this many tries the run gives up until the next period. */
    static final int MAX_ATTEMPTS = 3;

    private final LowStockJob job;

    /**
     * Creates the worker; WorkManager does this through Hilt.
     *
     * @param context the application context
     * @param parameters the work parameters
     * @param job the job to run
     */
    @AssistedInject
    public LowStockWorker(@Assisted @NonNull Context context, @Assisted @NonNull WorkerParameters parameters,
            @NonNull LowStockJob job) {
        super(context, parameters);
        this.job = Objects.requireNonNull(job, "job");
    }

    @NonNull
    @Override
    public Result doWork() {
        if (job.run() == LowStockJob.Outcome.RETRY && getRunAttemptCount() < MAX_ATTEMPTS) {
            return Result.retry();
        }
        return Result.success();
    }
}
