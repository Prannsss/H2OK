package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;

/**
 * A reporting period in the station's time zone (Asia/Manila): a day, a Monday-start week, a month
 * or a custom run of days. {@link #getStart()} is inclusive and {@link #getEnd()} is exclusive (the
 * midnight after the last day), so ranges next to each other never overlap. Immutable; the UI formats
 * the labels.
 */
public final class ReportRange {

    /** The station's time zone; every report date is worked out in it. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Manila");

    /** The longest custom range, in days. */
    public static final int MAX_CUSTOM_DAYS = 366;

    /** The kinds of range. */
    public enum Kind {
        /** One day. */
        DAY,
        /** Monday to Sunday. */
        WEEK,
        /** A calendar month. */
        MONTH,
        /** From one date to another, both included. */
        CUSTOM
    }

    private final Kind kind;
    private final LocalDate startDate;
    private final LocalDate endDate;

    private ReportRange(Kind kind, LocalDate startDate, LocalDate endDate) {
        this.kind = kind;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    /**
     * Creates a one-day range.
     *
     * @param date the day, required
     * @return the range
     */
    @NonNull
    public static ReportRange day(@NonNull LocalDate date) {
        Objects.requireNonNull(date, "date");
        return new ReportRange(Kind.DAY, date, date);
    }

    /**
     * Creates the Monday-to-Sunday week that holds a day.
     *
     * @param anyDayInWeek any day of the week, required
     * @return the range
     */
    @NonNull
    public static ReportRange week(@NonNull LocalDate anyDayInWeek) {
        Objects.requireNonNull(anyDayInWeek, "anyDayInWeek");
        LocalDate monday = anyDayInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new ReportRange(Kind.WEEK, monday, monday.plusDays(6));
    }

    /**
     * Creates a calendar month range.
     *
     * @param month the month, required
     * @return the range
     */
    @NonNull
    public static ReportRange month(@NonNull YearMonth month) {
        Objects.requireNonNull(month, "month");
        return new ReportRange(Kind.MONTH, month.atDay(1), month.atEndOfMonth());
    }

    /**
     * Creates a custom range, both dates included.
     *
     * @param from the first day, required
     * @param to the last day, required, not before {@code from}
     * @return the range
     * @throws ReportRangeException if {@code from} is after {@code to} or the range is longer than
     *         {@value #MAX_CUSTOM_DAYS} days
     */
    @NonNull
    public static ReportRange custom(@NonNull LocalDate from, @NonNull LocalDate to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (from.isAfter(to)) {
            throw new ReportRangeException(ReportRangeException.Problem.FROM_AFTER_TO,
                    "The start date " + from + " is after the end date " + to);
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_CUSTOM_DAYS) {
            throw new ReportRangeException(ReportRangeException.Problem.TOO_LONG,
                    "A custom range is at most " + MAX_CUSTOM_DAYS + " days");
        }
        return new ReportRange(Kind.CUSTOM, from, to);
    }

    /**
     * Returns the kind of range.
     *
     * @return the kind
     */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the first day.
     *
     * @return a date in Manila
     */
    @NonNull
    public LocalDate getStartDate() {
        return startDate;
    }

    /**
     * Returns the last day, included.
     *
     * @return a date in Manila
     */
    @NonNull
    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * Returns the start: midnight of the first day in Manila. Inclusive.
     *
     * @return the instant
     */
    @NonNull
    public Instant getStart() {
        return startDate.atStartOfDay(ZONE).toInstant();
    }

    /**
     * Returns the end: midnight after the last day in Manila. Exclusive.
     *
     * @return the instant
     */
    @NonNull
    public Instant getEnd() {
        return endDate.plusDays(1).atStartOfDay(ZONE).toInstant();
    }

    /**
     * Returns how many days the range covers.
     *
     * @return at least 1
     */
    public int getDayCount() {
        return (int) (ChronoUnit.DAYS.between(startDate, endDate) + 1);
    }

    /**
     * Tells whether a moment falls inside the range.
     *
     * @param instant the moment, required
     * @return true when {@code start <= instant < end}
     */
    public boolean contains(@NonNull Instant instant) {
        Objects.requireNonNull(instant, "instant");
        return !instant.isBefore(getStart()) && instant.isBefore(getEnd());
    }

    /**
     * Tells whether a Manila date falls inside the range.
     *
     * @param date the date, required
     * @return true when the date is between the first and last day
     */
    public boolean containsDate(@NonNull LocalDate date) {
        Objects.requireNonNull(date, "date");
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    /**
     * Tells whether {@link #previous()} and {@link #next()} work (not for a custom range).
     *
     * @return true for DAY, WEEK and MONTH
     */
    public boolean canStep() {
        return kind != Kind.CUSTOM;
    }

    /**
     * Returns the range before this one of the same kind.
     *
     * @return the previous day, week or month
     * @throws IllegalStateException for a custom range
     */
    @NonNull
    public ReportRange previous() {
        return step(-1);
    }

    /**
     * Returns the range after this one of the same kind.
     *
     * @return the next day, week or month
     * @throws IllegalStateException for a custom range
     */
    @NonNull
    public ReportRange next() {
        return step(1);
    }

    private ReportRange step(int direction) {
        switch (kind) {
            case DAY:
                return day(startDate.plusDays(direction));
            case WEEK:
                return week(startDate.plusWeeks(direction));
            case MONTH:
                return month(YearMonth.from(startDate).plusMonths(direction));
            default:
                throw new IllegalStateException("A custom range has no previous or next");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportRange)) {
            return false;
        }
        ReportRange other = (ReportRange) o;
        return kind == other.kind && startDate.equals(other.startDate) && endDate.equals(other.endDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, startDate, endDate);
    }

    @NonNull
    @Override
    public String toString() {
        return "ReportRange{" + kind + " " + startDate + ".." + endDate + '}';
    }
}
