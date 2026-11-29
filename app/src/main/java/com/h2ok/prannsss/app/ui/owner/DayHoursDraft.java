package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.TimeRange;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/**
 * An editable, possibly invalid copy of one day's opening hours. Unlike {@link DayHours} it can
 * hold a bad range while the owner is still editing, and it remembers the times of a day that was
 * switched to closed so switching it back on restores them. Immutable.
 */
public final class DayHoursDraft {

    private static final LocalTime DEFAULT_OPEN = LocalTime.of(8, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(17, 0);
    private static final LocalTime DEFAULT_BREAK_START = LocalTime.of(12, 0);
    private static final LocalTime DEFAULT_BREAK_END = LocalTime.of(13, 0);

    private final DayOfWeek day;
    private final boolean open;
    private final LocalTime openTime;
    private final LocalTime closeTime;
    private final boolean breakEnabled;
    private final LocalTime breakStart;
    private final LocalTime breakEnd;

    private DayHoursDraft(DayOfWeek day, boolean open, LocalTime openTime, LocalTime closeTime,
            boolean breakEnabled, LocalTime breakStart, LocalTime breakEnd) {
        this.day = Objects.requireNonNull(day, "day");
        this.open = open;
        this.openTime = Objects.requireNonNull(openTime, "openTime");
        this.closeTime = Objects.requireNonNull(closeTime, "closeTime");
        this.breakEnabled = breakEnabled;
        this.breakStart = Objects.requireNonNull(breakStart, "breakStart");
        this.breakEnd = Objects.requireNonNull(breakEnd, "breakEnd");
    }

    /**
     * Creates a draft from saved hours.
     *
     * @param day the weekday
     * @param saved the saved hours of that day
     * @return the draft
     */
    @NonNull
    public static DayHoursDraft from(@NonNull DayOfWeek day, @NonNull DayHours saved) {
        Objects.requireNonNull(saved, "saved");
        TimeRange hours = saved.getHours();
        TimeRange pause = saved.getBreakTime();
        return new DayHoursDraft(day, saved.isOpen(),
                hours == null ? DEFAULT_OPEN : hours.getStart(),
                hours == null ? DEFAULT_CLOSE : hours.getEnd(),
                pause != null,
                pause == null ? DEFAULT_BREAK_START : pause.getStart(),
                pause == null ? DEFAULT_BREAK_END : pause.getEnd());
    }

    /** Returns the weekday. */
    @NonNull
    public DayOfWeek getDay() {
        return day;
    }

    /** Returns true when the station opens on this day. */
    public boolean isOpen() {
        return open;
    }

    /** Returns true when the day has a break. */
    public boolean isBreakEnabled() {
        return breakEnabled;
    }

    /**
     * Returns one of the four times.
     *
     * @param field which time
     * @return the time
     */
    @NonNull
    public LocalTime getTime(@NonNull HoursField field) {
        switch (Objects.requireNonNull(field, "field")) {
            case OPEN:
                return openTime;
            case CLOSE:
                return closeTime;
            case BREAK_START:
                return breakStart;
            case BREAK_END:
                return breakEnd;
            default:
                throw new IllegalArgumentException("Unknown field " + field);
        }
    }

    /**
     * Returns a copy that is open or closed.
     *
     * @param value true to open the day
     * @return the new draft
     */
    @NonNull
    public DayHoursDraft withOpen(boolean value) {
        return new DayHoursDraft(day, value, openTime, closeTime, breakEnabled, breakStart,
                breakEnd);
    }

    /**
     * Returns a copy with one time changed.
     *
     * @param field which time to change
     * @param value the new time
     * @return the new draft
     */
    @NonNull
    public DayHoursDraft withTime(@NonNull HoursField field, @NonNull LocalTime value) {
        Objects.requireNonNull(value, "value");
        switch (Objects.requireNonNull(field, "field")) {
            case OPEN:
                return new DayHoursDraft(day, open, value, closeTime, breakEnabled, breakStart,
                        breakEnd);
            case CLOSE:
                return new DayHoursDraft(day, open, openTime, value, breakEnabled, breakStart,
                        breakEnd);
            case BREAK_START:
                return new DayHoursDraft(day, open, openTime, closeTime, breakEnabled, value,
                        breakEnd);
            case BREAK_END:
                return new DayHoursDraft(day, open, openTime, closeTime, breakEnabled, breakStart,
                        value);
            default:
                throw new IllegalArgumentException("Unknown field " + field);
        }
    }

    /**
     * Returns a copy with the break switched on or off.
     *
     * @param value true to give the day a break
     * @return the new draft
     */
    @NonNull
    public DayHoursDraft withBreakEnabled(boolean value) {
        return new DayHoursDraft(day, open, openTime, closeTime, value, breakStart, breakEnd);
    }

    /**
     * Checks the draft.
     *
     * @return the first problem, or null when the draft can be saved
     */
    @Nullable
    public DayError validate() {
        if (!open) {
            return null;
        }
        if (!closeTime.isAfter(openTime)) {
            return DayError.CLOSE_NOT_AFTER_OPEN;
        }
        if (!breakEnabled) {
            return null;
        }
        if (!breakEnd.isAfter(breakStart)) {
            return DayError.BREAK_END_NOT_AFTER_START;
        }
        if (breakStart.isBefore(openTime) || breakEnd.isAfter(closeTime)) {
            return DayError.BREAK_OUTSIDE_HOURS;
        }
        return null;
    }

    /**
     * Converts to saved hours.
     *
     * @return the hours
     * @throws IllegalStateException when the draft is invalid
     */
    @NonNull
    public DayHours toDayHours() {
        DayError error = validate();
        if (error != null) {
            throw new IllegalStateException("Invalid hours for " + day + ": " + error);
        }
        if (!open) {
            return DayHours.closed();
        }
        DayHours hours = DayHours.of(openTime, closeTime);
        return breakEnabled ? hours.withBreak(breakStart, breakEnd) : hours;
    }

    /**
     * Tells whether this draft would save exactly the given hours.
     *
     * @param saved the saved hours
     * @return true when nothing would change
     */
    public boolean matches(@NonNull DayHours saved) {
        Objects.requireNonNull(saved, "saved");
        if (validate() != null) {
            return false;
        }
        return toDayHours().equals(saved);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DayHoursDraft)) {
            return false;
        }
        DayHoursDraft other = (DayHoursDraft) o;
        return day == other.day && open == other.open && breakEnabled == other.breakEnabled
                && openTime.equals(other.openTime) && closeTime.equals(other.closeTime)
                && breakStart.equals(other.breakStart) && breakEnd.equals(other.breakEnd);
    }

    @Override
    public int hashCode() {
        return Objects.hash(day, open, openTime, closeTime, breakEnabled, breakStart, breakEnd);
    }

    @NonNull
    @Override
    public String toString() {
        return "DayHoursDraft{" + day + ", open=" + open + ", " + openTime + "-" + closeTime
                + ", break=" + breakEnabled + " " + breakStart + "-" + breakEnd + "}";
    }
}
