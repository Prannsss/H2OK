package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import java.time.Instant;

/** Holds the one reminder run that is waiting for its moment. */
public interface ReminderQueue {

    /**
     * Queues the reminder run for a moment, replacing the one that was waiting.
     *
     * @param fireAt when to show the reminders, required
     * @param now the current moment, to work out the delay, required
     */
    void scheduleFire(@NonNull Instant fireAt, @NonNull Instant now);

    /** Removes the waiting reminder run, if any. */
    void cancelFire();
}
