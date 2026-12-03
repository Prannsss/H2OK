package com.h2ok.prannsss.app.work;

/** Queues and cancels the background jobs of the schedules feature. */
public interface JobScheduler {

    /** Queues the daily order run if it is not queued yet (it keeps the existing one). */
    void enqueueDaily();

    /** Queues a one-time order run and a fresh reminder plan, replacing any that are waiting. */
    void runNow();

    /** Queues a fresh reminder plan only (no order run), replacing any that is waiting. */
    void planReminders();

    /** Cancels the reminder plan and the waiting reminder run; the order jobs keep going. */
    void cancelReminders();

    /** Cancels every job of the schedules feature (sign-out). */
    void cancelAll();
}
