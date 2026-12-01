package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * A delivery the planner will not create, with the reason. The planner reports the same skip on
 * every run until the day passes, so the buyer's inbox note must be written with the fixed id
 * {@link #getNotificationId()} and only if absent. Immutable.
 */
public final class OccurrenceSkip {

    private final Schedule schedule;
    private final LocalDate date;
    private final SkipReason reason;

    /**
     * Creates a skip.
     *
     * @param schedule the schedule, required
     * @param date the delivery date that is left out, required
     * @param reason why, required
     */
    public OccurrenceSkip(@NonNull Schedule schedule, @NonNull LocalDate date, @NonNull SkipReason reason) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.date = Objects.requireNonNull(date, "date");
        this.reason = Objects.requireNonNull(reason, "reason");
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
     * Returns the date that is left out.
     *
     * @return the date
     */
    @NonNull
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns why.
     *
     * @return the reason
     */
    @NonNull
    public SkipReason getReason() {
        return reason;
    }

    /**
     * Returns the fixed id of the inbox note, so writing it twice leaves one note.
     *
     * @return {@code skip_{scheduleId}_{yyyyMMdd}}
     */
    @NonNull
    public String getNotificationId() {
        return "skip_" + schedule.getId() + "_" + DateTimeFormatter.BASIC_ISO_DATE.format(date);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OccurrenceSkip)) {
            return false;
        }
        OccurrenceSkip other = (OccurrenceSkip) o;
        return schedule.equals(other.schedule) && date.equals(other.date) && reason == other.reason;
    }

    @Override
    public int hashCode() {
        return Objects.hash(schedule, date, reason);
    }

    @Override
    public String toString() {
        return "OccurrenceSkip{" + schedule.getId() + " " + date + " " + reason + '}';
    }
}
