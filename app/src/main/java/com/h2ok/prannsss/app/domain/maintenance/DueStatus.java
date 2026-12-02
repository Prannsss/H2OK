package com.h2ok.prannsss.app.domain.maintenance;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** How urgent a maintenance task is on a given day. */
public enum DueStatus {
    /** The due date has passed. */
    OVERDUE,
    /** Due today or within the next {@value #SOON_DAYS} days. */
    DUE_SOON,
    /** Not due for a while. */
    OK;

    /** How many days ahead (counting today as day 0) a task counts as due soon. */
    public static final int SOON_DAYS = 3;

    /**
     * Works out the status of a due date.
     *
     * @param nextDue the due date, required
     * @param today today in Manila, required
     * @return OVERDUE when {@code nextDue < today}, DUE_SOON when it is today or within
     *         {@value #SOON_DAYS} days, otherwise OK
     */
    @NonNull
    public static DueStatus of(@NonNull LocalDate nextDue, @NonNull LocalDate today) {
        Objects.requireNonNull(nextDue, "nextDue");
        Objects.requireNonNull(today, "today");
        long days = ChronoUnit.DAYS.between(today, nextDue);
        if (days < 0) {
            return OVERDUE;
        }
        return days <= SOON_DAYS ? DUE_SOON : OK;
    }

    /**
     * Works out the status of a task.
     *
     * @param task the task, required
     * @param today today in Manila, required
     * @return the status
     */
    @NonNull
    public static DueStatus of(@NonNull MaintenanceTask task, @NonNull LocalDate today) {
        return of(Objects.requireNonNull(task, "task").getNextDue(), today);
    }
}
