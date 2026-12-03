package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

/**
 * {@link JobScheduler} on WorkManager. The queued works survive app restarts and phone reboots
 * (WorkManager keeps them in its own database and restores them), so nothing here listens for boot.
 */
public final class WorkManagerJobScheduler implements JobScheduler {

    /** The daily run repeats about once a day. */
    static final long DAILY_HOURS = 24L;

    private final Context context;

    /**
     * Creates the scheduler.
     *
     * @param context any context; the application context is kept, required
     */
    @Inject
    public WorkManagerJobScheduler(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context").getApplicationContext();
    }

    @Override
    public void enqueueDaily() {
        PeriodicWorkRequest daily = new PeriodicWorkRequest.Builder(ScheduleOrderWorker.class, DAILY_HOURS,
                TimeUnit.HOURS).setConstraints(online()).build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WorkNames.DAILY_ORDERS,
                ExistingPeriodicWorkPolicy.KEEP, daily);
    }

    @Override
    public void runNow() {
        WorkManager manager = WorkManager.getInstance(context);
        manager.enqueueUniqueWork(WorkNames.ORDERS_NOW, ExistingWorkPolicy.REPLACE,
                new OneTimeWorkRequest.Builder(ScheduleOrderWorker.class).setConstraints(online()).build());
        planReminders();
    }

    @Override
    public void planReminders() {
        WorkManager.getInstance(context).enqueueUniqueWork(WorkNames.REMINDER_PLAN, ExistingWorkPolicy.REPLACE,
                new OneTimeWorkRequest.Builder(ReminderWorker.class).build());
    }

    @Override
    public void cancelReminders() {
        WorkManager manager = WorkManager.getInstance(context);
        manager.cancelUniqueWork(WorkNames.REMINDER_PLAN);
        manager.cancelUniqueWork(WorkNames.REMINDER_FIRE);
    }

    @Override
    public void cancelAll() {
        WorkManager manager = WorkManager.getInstance(context);
        manager.cancelUniqueWork(WorkNames.DAILY_ORDERS);
        manager.cancelUniqueWork(WorkNames.ORDERS_NOW);
        manager.cancelUniqueWork(WorkNames.REMINDER_PLAN);
        manager.cancelUniqueWork(WorkNames.REMINDER_FIRE);
    }

    private static Constraints online() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }
}
