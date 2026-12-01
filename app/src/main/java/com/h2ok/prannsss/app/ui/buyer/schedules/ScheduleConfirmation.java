package com.h2ok.prannsss.app.ui.buyer.schedules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.Objects;

/** A question the Schedules tab must ask before it changes a schedule. Immutable. */
public final class ScheduleConfirmation {

    /** What the buyer is about to do. */
    public enum Kind {
        /** Turn a schedule off. */
        PAUSE,
        /** Skip the next delivery. */
        SKIP,
        /** Delete a schedule. */
        DELETE
    }

    private final Kind kind;
    private final String scheduleId;
    private final LocalDate date;

    /**
     * Creates a question.
     *
     * @param kind what is about to happen
     * @param scheduleId the schedule it concerns
     * @param date the delivery to skip for {@link Kind#SKIP}, otherwise null
     */
    public ScheduleConfirmation(@NonNull Kind kind, @NonNull String scheduleId, @Nullable LocalDate date) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.scheduleId = Objects.requireNonNull(scheduleId, "scheduleId");
        this.date = date;
    }

    /** Returns what is about to happen. */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /** Returns the schedule it concerns. */
    @NonNull
    public String getScheduleId() {
        return scheduleId;
    }

    /** Returns the delivery that would be skipped, or null. */
    @Nullable
    public LocalDate getDate() {
        return date;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ScheduleConfirmation)) {
            return false;
        }
        ScheduleConfirmation other = (ScheduleConfirmation) o;
        return kind == other.kind && scheduleId.equals(other.scheduleId) && Objects.equals(date, other.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, scheduleId, date);
    }

    @NonNull
    @Override
    public String toString() {
        return "ScheduleConfirmation{" + kind + ' ' + scheduleId + ' ' + date + '}';
    }
}
