package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

/** {@link LowStockScheduler} on WorkManager: one unique periodic work that survives restarts and reboots. */
public final class WorkManagerLowStockScheduler implements LowStockScheduler {

    /** The check repeats about twice a day, so a drop is noticed within half a day with the app closed. */
    static final long PERIOD_HOURS = 12L;

    private final Context context;

    /**
     * Creates the scheduler.
     *
     * @param context any context; the application context is kept, required
     */
    @Inject
    public WorkManagerLowStockScheduler(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context").getApplicationContext();
    }

    @Override
    public void enqueueDaily() {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(LowStockWorker.class, PERIOD_HOURS,
                TimeUnit.HOURS).build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WorkNames.LOW_STOCK_DAILY,
                ExistingPeriodicWorkPolicy.KEEP, request);
    }

    @Override
    public void cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WorkNames.LOW_STOCK_DAILY);
    }
}
