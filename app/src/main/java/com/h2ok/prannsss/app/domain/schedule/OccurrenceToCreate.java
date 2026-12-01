package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One order the planner wants created: a schedule on a date, with the fixed order id
 * {@code sched_{scheduleId}_{yyyyMMdd}}. Immutable.
 */
public final class OccurrenceToCreate {

    private final Schedule schedule;
    private final LocalDate date;

    /**
     * Creates an occurrence.
     *
     * @param schedule the schedule, required
     * @param date the delivery date, required
     */
    public OccurrenceToCreate(@NonNull Schedule schedule, @NonNull LocalDate date) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.date = Objects.requireNonNull(date, "date");
    }

    /**
     * Returns the schedule.
     *
     * @return the schedule
     */
    @NonNull
    public Schedule getSchedule() {
        return schedule;
    }

    /**
     * Returns the delivery date.
     *
     * @return the date in the station's zone
     */
    @NonNull
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns the order's document id.
     *
     * @return {@code sched_{scheduleId}_{yyyyMMdd}}
     */
    @NonNull
    public String getOrderId() {
        return ScheduledOrderIds.idFor(schedule.getId(), date);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OccurrenceToCreate)) {
            return false;
        }
        OccurrenceToCreate other = (OccurrenceToCreate) o;
        return schedule.equals(other.schedule) && date.equals(other.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(schedule, date);
    }

    @Override
    public String toString() {
        return "OccurrenceToCreate{" + getOrderId() + '}';
    }
}
