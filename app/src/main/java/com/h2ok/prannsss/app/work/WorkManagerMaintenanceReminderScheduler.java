package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceReminder;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceReminderPlanner;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

/**
 * {@link MaintenanceReminderScheduler} on WorkManager: one unique one-time work with an initial delay
 * up to the reminder time, replaced whenever the plan changes. It survives restarts and reboots.
 */
public final class WorkManagerMaintenanceReminderScheduler implements MaintenanceReminderScheduler {

    private final Context context;
    private final Clock clock;

    /**
     * Creates the scheduler.
     *
     * @param context any context; the application context is kept, required
     * @param clock tells the current time, required
     */
    @Inject
    public WorkManagerMaintenanceReminderScheduler(@NonNull @ApplicationContext Context context,
            @NonNull Clock clock) {
        this.context = Objects.requireNonNull(context, "context").getApplicationContext();
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Works out how long to wait before a reminder time.
     *
     * @param at the reminder time, required
     * @param now the current time, required
     * @return the delay in milliseconds, never negative
     */
    static long delayMillis(@NonNull Instant at, @NonNull Instant now) {
        return Math.max(0L, at.toEpochMilli() - now.toEpochMilli());
    }

    @Override
    public void schedule(@NonNull List<MaintenanceTask> tasks) {
        MaintenanceReminder reminder = MaintenanceReminderPlanner.nextReminder(
                Objects.requireNonNull(tasks, "tasks"), clock);
        if (reminder == null) {
            cancel();
        } else {
            scheduleAt(reminder.getAt());
        }
    }

    @Override
    public void scheduleAt(@NonNull Instant at) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(MaintenanceReminderWorker.class)
                .setInitialDelay(delayMillis(Objects.requireNonNull(at, "at"), clock.instant()),
                        TimeUnit.MILLISECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(WorkNames.MAINTENANCE_REMINDER,
                ExistingWorkPolicy.REPLACE, request);
    }

    @Override
    public void cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WorkNames.MAINTENANCE_REMINDER);
    }
}
