package com.h2ok.prannsss.app.domain.maintenance;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Works out the next maintenance reminder (plan decision D5): a task is reminded on its due date at
 * 8 AM Manila time. A task already overdue is reminded at the next 8 AM, and again each 8 AM until
 * it is marked done. Pure; the worker schedules the result and plans again after each reminder and
 * after any task change.
 */
public final class MaintenanceReminderPlanner {

    /** The default time of day for reminders. */
    public static final LocalTime DEFAULT_TIME = LocalTime.of(8, 0);

    private MaintenanceReminderPlanner() {
    }

    /**
     * Finds the next reminder at 8 AM.
     *
     * @param tasks the maintenance tasks, required
     * @param clock supplies "now", required
     * @return the next reminder, or null when there are no tasks
     */
    @Nullable
    public static MaintenanceReminder nextReminder(@NonNull List<MaintenanceTask> tasks, @NonNull Clock clock) {
        return nextReminder(tasks, clock, DEFAULT_TIME);
    }

    /**
     * Finds the next reminder.
     *
     * @param tasks the maintenance tasks, required
     * @param clock supplies "now", required
     * @param at the time of day in Manila, required
     * @return the earliest reminder that is after now with every task due at that moment (tasks that
     *         share the instant are grouped, sorted by due date then name), or null when there are no
     *         tasks
     */
    @Nullable
    public static MaintenanceReminder nextReminder(@NonNull List<MaintenanceTask> tasks, @NonNull Clock clock,
            @NonNull LocalTime at) {
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(at, "at");
        ZonedDateTime now = clock.instant().atZone(ReportRange.ZONE);
        Instant nextSlot = nextTimeAfter(now, at);
        Instant best = null;
        List<MaintenanceTask> group = new ArrayList<>();
        for (MaintenanceTask task : tasks) {
            Instant due = task.getNextDue().atTime(at).atZone(ReportRange.ZONE).toInstant();
            Instant when = due.isAfter(now.toInstant()) ? due : nextSlot;
            if (best == null || when.isBefore(best)) {
                best = when;
                group.clear();
                group.add(task);
            } else if (when.equals(best)) {
                group.add(task);
            }
        }
        if (best == null) {
            return null;
        }
        group.sort(Comparator.comparing(MaintenanceTask::getNextDue).thenComparing(MaintenanceTask::getName)
                .thenComparing(MaintenanceTask::getId));
        return new MaintenanceReminder(best, group);
    }

    /** The first moment strictly after now that is {@code at} o'clock in Manila. */
    private static Instant nextTimeAfter(ZonedDateTime now, LocalTime at) {
        LocalDate day = now.toLocalDate();
        ZonedDateTime candidate = day.atTime(at).atZone(ReportRange.ZONE);
        if (!candidate.toInstant().isAfter(now.toInstant())) {
            candidate = day.plusDays(1).atTime(at).atZone(ReportRange.ZONE);
        }
        return candidate.toInstant();
    }
}
