package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

/**
 * {@link ReminderQueue} on WorkManager: one unique delayed work, replaced whenever the next reminder
 * changes. It has no network constraint: the reminder reads the phone's cached data, so it still
 * shows at 7 PM without a connection. WorkManager may run it a little late in Doze; the planning step
 * drops a reminder that is more than {@link ReminderTiming#MAX_LATE} late.
 */
public final class WorkManagerReminderQueue implements ReminderQueue {

    private final Context context;

    /**
     * Creates the queue.
     *
     * @param context any context; the application context is kept, required
     */
    @Inject
    public WorkManagerReminderQueue(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context").getApplicationContext();
    }

    @Override
    public void scheduleFire(@NonNull Instant fireAt, @NonNull Instant now) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInitialDelay(ReminderTiming.delay(fireAt, now).toMillis(), TimeUnit.MILLISECONDS)
                .setInputData(ReminderWorker.fireInput(fireAt))
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(WorkNames.REMINDER_FIRE, ExistingWorkPolicy.REPLACE,
                request);
    }

    @Override
    public void cancelFire() {
        WorkManager.getInstance(context).cancelUniqueWork(WorkNames.REMINDER_FIRE);
    }
}
