package com.h2ok.prannsss.app.domain.maintenance;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** One maintenance reminder to schedule: when to show it and which tasks it is about. Immutable. */
public final class MaintenanceReminder {

    private final Instant at;
    private final List<MaintenanceTask> tasks;

    MaintenanceReminder(Instant at, List<MaintenanceTask> tasks) {
        this.at = Objects.requireNonNull(at, "at");
        this.tasks = List.copyOf(tasks);
    }

    /**
     * Returns when to show the reminder.
     *
     * @return the instant
     */
    @NonNull
    public Instant getAt() {
        return at;
    }

    /**
     * Returns the tasks that are due (or overdue) at that moment, by name.
     *
     * @return an unmodifiable, non-empty list
     */
    @NonNull
    public List<MaintenanceTask> getTasks() {
        return tasks;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MaintenanceReminder)) {
            return false;
        }
        MaintenanceReminder other = (MaintenanceReminder) o;
        return at.equals(other.at) && tasks.equals(other.tasks);
    }

    @Override
    public int hashCode() {
        return Objects.hash(at, tasks);
    }

    @NonNull
    @Override
    public String toString() {
        return "MaintenanceReminder{" + at + " tasks=" + tasks.size() + '}';
    }
}
