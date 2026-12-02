package com.h2ok.prannsss.app.ui.owner.maintenance;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** The Maintenance list: tasks by next due date with their status for one day. Immutable. */
public final class MaintenanceContent {

    private final LocalDate today;
    private final List<MaintenanceRow> rows;

    private MaintenanceContent(LocalDate today, List<MaintenanceRow> rows) {
        this.today = today;
        this.rows = List.copyOf(rows);
    }

    /**
     * Sorts the tasks by next due date, then name, and works out each status.
     *
     * @param tasks the tasks, required
     * @param today today in Manila, required
     * @return the content
     */
    @NonNull
    public static MaintenanceContent of(@NonNull List<MaintenanceTask> tasks, @NonNull LocalDate today) {
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(today, "today");
        List<MaintenanceTask> sorted = new ArrayList<>(tasks);
        sorted.sort(Comparator.comparing(MaintenanceTask::getNextDue).thenComparing(MaintenanceTask::getName)
                .thenComparing(MaintenanceTask::getId));
        List<MaintenanceRow> rows = new ArrayList<>();
        for (MaintenanceTask task : sorted) {
            rows.add(new MaintenanceRow(task, DueStatus.of(task, today)));
        }
        return new MaintenanceContent(today, rows);
    }

    /**
     * Returns the day the statuses are for.
     *
     * @return today in Manila
     */
    @NonNull
    public LocalDate getToday() {
        return today;
    }

    /**
     * Returns the rows, most urgent first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<MaintenanceRow> getRows() {
        return rows;
    }

    /**
     * Tells whether there is no task.
     *
     * @return true when empty
     */
    public boolean isEmpty() {
        return rows.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MaintenanceContent)) {
            return false;
        }
        MaintenanceContent other = (MaintenanceContent) o;
        return today.equals(other.today) && rows.equals(other.rows);
    }

    @Override
    public int hashCode() {
        return Objects.hash(today, rows);
    }

    @NonNull
    @Override
    public String toString() {
        return "MaintenanceContent{" + today + " rows=" + rows.size() + '}';
    }
}
