package com.h2ok.prannsss.app.ui.owner.maintenance;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.util.Objects;

/** One task on the Maintenance list with its status for today. Immutable. */
public final class MaintenanceRow {

    private final MaintenanceTask task;
    private final DueStatus status;

    /**
     * Creates a row.
     *
     * @param task the task, required
     * @param status how urgent it is today, required
     */
    public MaintenanceRow(@NonNull MaintenanceTask task, @NonNull DueStatus status) {
        this.task = Objects.requireNonNull(task, "task");
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Returns the task.
     *
     * @return the task
     */
    @NonNull
    public MaintenanceTask getTask() {
        return task;
    }

    /**
     * Returns the status for today.
     *
     * @return overdue, due soon or OK
     */
    @NonNull
    public DueStatus getStatus() {
        return status;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MaintenanceRow)) {
            return false;
        }
        MaintenanceRow other = (MaintenanceRow) o;
        return task.equals(other.task) && status == other.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(task, status);
    }

    @NonNull
    @Override
    public String toString() {
        return "MaintenanceRow{" + task.getName() + " " + status + '}';
    }
}
