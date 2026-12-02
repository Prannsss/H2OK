package com.h2ok.prannsss.app.domain.maintenance;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/** Works out maintenance due dates. Utility class. */
public final class NextDue {

    private NextDue() {
    }

    /**
     * Returns the next due date after a task was done: the day it was done plus its interval.
     *
     * @param task the task, required
     * @param doneOn the day it was done in Manila, required
     * @return the due date
     */
    @NonNull
    public static LocalDate afterDone(@NonNull MaintenanceTask task, @NonNull LocalDate doneOn) {
        Objects.requireNonNull(doneOn, "doneOn");
        return doneOn.plusDays(Objects.requireNonNull(task, "task").getIntervalDays());
    }

    /**
     * Marks a task as done: sets the last-done date, moves the next due date by the interval from
     * that day, and stamps the change time.
     *
     * @param task the task, required
     * @param doneOn the day it was done in Manila, required
     * @param now the current time, required
     * @return the updated task
     */
    @NonNull
    public static MaintenanceTask markDone(@NonNull MaintenanceTask task, @NonNull LocalDate doneOn,
            @NonNull Instant now) {
        Objects.requireNonNull(now, "now");
        return task.toBuilder().lastDone(doneOn).nextDue(afterDone(task, doneOn)).updatedAt(now).build();
    }
}
