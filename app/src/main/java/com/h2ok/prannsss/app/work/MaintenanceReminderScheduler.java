package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.time.Instant;
import java.util.List;

/**
 * Queues and cancels the owner's next maintenance reminder: one unique one-time work at the time
 * {@code MaintenanceReminderPlanner} picks. Queuing again replaces the earlier one.
 */
public interface MaintenanceReminderScheduler {

    /**
     * Plans the next reminder for these tasks and queues it, replacing the earlier one; cancels the
     * queued reminder when there is no task.
     *
     * @param tasks every maintenance task, required
     */
    void schedule(@NonNull List<MaintenanceTask> tasks);

    /**
     * Queues a reminder run at a given time, replacing the earlier one.
     *
     * @param at when the worker should run, required
     */
    void scheduleAt(@NonNull Instant at);

    /** Cancels the queued reminder (sign-out, or a buyer account). */
    void cancel();
}
