package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.Nullable;

import java.time.LocalTime;
import java.util.Objects;

/**
 * The opening hours of one weekday, with an optional lunch break inside them. Immutable.
 * A closed day has no hours and no break.
 */
public final class DayHours {

    private final boolean open;
    private final TimeRange hours;
    private final TimeRange breakTime;

    private DayHours(boolean open, @Nullable TimeRange hours, @Nullable TimeRange breakTime) {
        if (open && hours == null) {
            throw new IllegalArgumentException("An open day needs opening hours");
        }
        if (!open && (hours != null || breakTime != null)) {
            throw new IllegalArgumentException("A closed day cannot have hours or a break");
        }
        if (breakTime != null && (breakTime.getStart().isBefore(hours.getStart())
                || breakTime.getEnd().isAfter(hours.getEnd()))) {
            throw new IllegalArgumentException(
                    "Break " + breakTime.display() + " must lie inside hours " + hours.display());
        }
        this.open = open;
        this.hours = hours;
        this.breakTime = breakTime;
    }

    /**
     * Returns a closed day.
     *
     * @return a day with no hours
     */
    public static DayHours closed() {
        return new DayHours(false, null, null);
    }

    /**
     * Returns an open day without a break.
     *
     * @param open the opening time, required
     * @param close the closing time, required, after {@code open}
     * @return the open day
     * @throws IllegalArgumentException if the close time is not after the open time
     */
    public static DayHours of(LocalTime open, LocalTime close) {
        return new DayHours(true, new TimeRange(open, close), null);
    }

    /**
     * Returns this open day with a lunch break added or replaced.
     *
     * @param start the break start, required
     * @param end the break end, required, after {@code start}
     * @return a new day with the break
     * @throws IllegalStateException if this day is closed
     * @throws IllegalArgumentException if the break is not inside the opening hours
     */
    public DayHours withBreak(LocalTime start, LocalTime end) {
        if (!open) {
            throw new IllegalStateException("Cannot add a break to a closed day");
        }
        return new DayHours(true, hours, new TimeRange(start, end));
    }

    /**
     * Tells whether the station is open on this day.
     *
     * @return true if the day is open
     */
    public boolean isOpen() {
        return open;
    }

    /**
     * Returns the opening hours.
     *
     * @return the hours, or null for a closed day
     */
    @Nullable
    public TimeRange getHours() {
        return hours;
    }

    /**
     * Returns the lunch break.
     *
     * @return the break, or null if there is none
     */
    @Nullable
    public TimeRange getBreakTime() {
        return breakTime;
    }

    /**
     * Tells whether the station is taking orders at a time on this day. Inside the hours,
     * outside the break.
     *
     * @param time the time, not null
     * @return true if open at that time
     * @throws NullPointerException if {@code time} is null
     */
    public boolean isOpenAt(LocalTime time) {
        Objects.requireNonNull(time, "time");
        if (!open || !hours.contains(time)) {
            return false;
        }
        return breakTime == null || !breakTime.contains(time);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DayHours)) {
            return false;
        }
        DayHours other = (DayHours) o;
        return open == other.open
                && Objects.equals(hours, other.hours)
                && Objects.equals(breakTime, other.breakTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(open, hours, breakTime);
    }

    @Override
    public String toString() {
        if (!open) {
            return "DayHours{closed}";
        }
        return "DayHours{" + hours.display()
                + (breakTime == null ? "" : ", break " + breakTime.display()) + "}";
    }
}
