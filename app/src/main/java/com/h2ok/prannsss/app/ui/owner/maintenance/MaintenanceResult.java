package com.h2ok.prannsss.app.ui.owner.maintenance;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.Objects;

/** A one-shot result with the details its words need. Immutable. */
public final class MaintenanceResult {

    private final MaintenanceMessage message;
    private final String taskName;
    private final LocalDate nextDue;

    /**
     * Creates a result.
     *
     * @param message what happened, required
     * @param taskName the task it is about, may be null
     * @param nextDue the task's next due date, may be null
     */
    public MaintenanceResult(@NonNull MaintenanceMessage message, @Nullable String taskName,
            @Nullable LocalDate nextDue) {
        this.message = Objects.requireNonNull(message, "message");
        this.taskName = taskName;
        this.nextDue = nextDue;
    }

    /**
     * Returns what happened.
     *
     * @return the message
     */
    @NonNull
    public MaintenanceMessage getMessage() {
        return message;
    }

    /**
     * Returns the task name.
     *
     * @return the name, or null
     */
    @Nullable
    public String getTaskName() {
        return taskName;
    }

    /**
     * Returns the task's next due date.
     *
     * @return the date, or null
     */
    @Nullable
    public LocalDate getNextDue() {
        return nextDue;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MaintenanceResult)) {
            return false;
        }
        MaintenanceResult other = (MaintenanceResult) o;
        return message == other.message && Objects.equals(taskName, other.taskName)
                && Objects.equals(nextDue, other.nextDue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(message, taskName, nextDue);
    }

    @NonNull
    @Override
    public String toString() {
        return "MaintenanceResult{" + message + " " + taskName + " " + nextDue + '}';
    }
}
