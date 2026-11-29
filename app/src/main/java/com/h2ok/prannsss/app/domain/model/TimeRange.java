package com.h2ok.prannsss.app.domain.model;

import java.time.LocalTime;
import java.util.Objects;

/** A half-open time window {@code [start, end)} within one day. Immutable. */
public final class TimeRange {

    private final LocalTime start;
    private final LocalTime end;

    /**
     * Creates a time range.
     *
     * @param start the inclusive start, required
     * @param end the exclusive end, required, must be after {@code start}
     * @throws NullPointerException if either argument is null
     * @throws IllegalArgumentException if {@code end} is not after {@code start}
     */
    public TimeRange(LocalTime start, LocalTime end) {
        this.start = Objects.requireNonNull(start, "start");
        this.end = Objects.requireNonNull(end, "end");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end " + end + " must be after start " + start);
        }
    }

    /**
     * Returns the inclusive start.
     *
     * @return the start time
     */
    public LocalTime getStart() {
        return start;
    }

    /**
     * Returns the exclusive end.
     *
     * @return the end time
     */
    public LocalTime getEnd() {
        return end;
    }

    /**
     * Tells whether a time falls inside the range. Start is inclusive, end is exclusive.
     *
     * @param time the time to test, not null
     * @return true if {@code start <= time < end}
     * @throws NullPointerException if {@code time} is null
     */
    public boolean contains(LocalTime time) {
        Objects.requireNonNull(time, "time");
        return !time.isBefore(start) && time.isBefore(end);
    }

    /**
     * Returns the range for display, using an en dash between the times.
     *
     * @return for example {@code 08:00–17:00}
     */
    public String display() {
        return formatTime(start) + "–" + formatTime(end);
    }

    static String formatTime(LocalTime time) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", time.getHour(), time.getMinute());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TimeRange)) {
            return false;
        }
        TimeRange other = (TimeRange) o;
        return start.equals(other.start) && end.equals(other.end);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, end);
    }

    @Override
    public String toString() {
        return "TimeRange{" + display() + "}";
    }
}
