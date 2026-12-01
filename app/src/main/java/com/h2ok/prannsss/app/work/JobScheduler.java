package com.h2ok.prannsss.app.work;

/** Queues and cancels the background jobs of the schedules feature. */
public interface JobScheduler {

    /** Queues the daily order run if it is not queued yet (it keeps the existing one). */
    void enqueueDaily();

    /** Queues a one-time order run and a fresh reminder plan, replacing any that are waiting. */
    void runNow();

    /** Cancels every job of the schedules feature (sign-out). */
    void cancelAll();
}
