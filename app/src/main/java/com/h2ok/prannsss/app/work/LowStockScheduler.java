package com.h2ok.prannsss.app.work;

/** Queues and cancels the owner's daily low-stock check. */
public interface LowStockScheduler {

    /** Queues the daily check if it is not queued yet (it keeps the existing one). */
    void enqueueDaily();

    /** Cancels the daily check (sign-out, or a buyer account). */
    void cancel();
}
