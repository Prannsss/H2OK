package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Which dates a {@link Schedule} delivers on. All dates are plain {@link LocalDate}s in the
 * station's zone ({@link SlotRules#STATION_ZONE}, Asia/Manila, no daylight saving), so there is no
 * time-zone arithmetic here. Stateless.
 *
 * <p>A date is a delivery date when its weekday is one of the schedule's days, it is not before the
 * start date, it falls in an "on" week, and it is not the skip date. Weeks are ISO weeks (Monday
 * first). For an interval of 2 weeks the "on" weeks are the week containing the start date, then
 * every second week after it; a start date in the middle of a week counts that week, but days
 * earlier than the start date are not deliveries. The schedule's {@code active} switch is
 * <em>not</em> considered here; callers (planner, reminder planner) check it.
 */
public final class Recurrence {

    /** How far ahead the search looks for deliveries; far more than two weeks times a few dozen. */
    static final int SEARCH_LIMIT_DAYS = 400;

    private Recurrence() {
    }

    /**
     * Tells whether the schedule delivers on a date.
     *
     * @param schedule the schedule, required
     * @param date the day, required
     * @return true when it is a delivery date (see the class description)
     */
    public static boolean deliversOn(@NonNull Schedule schedule, @NonNull LocalDate date) {
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(date, "date");
        return !date.equals(schedule.getSkipDate()) && deliversIgnoringSkip(schedule, date);
    }

    /**
     * Same as {@link #deliversOn} but ignores the skip date; used to find the delivery to skip and
     * to show a skipped delivery as skipped.
     *
     * @param schedule the schedule, required
     * @param date the day, required
     * @return true when the date follows the weekday, start date and interval rules
     */
    public static boolean deliversIgnoringSkip(@NonNull Schedule schedule, @NonNull LocalDate date) {
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(date, "date");
        if (date.isBefore(schedule.getStartDate()) || !schedule.getDaysOfWeek().contains(date.getDayOfWeek())) {
            return false;
        }
        return weeksFromStartWeek(schedule.getStartDate(), date) % schedule.getIntervalWeeks() == 0;
    }

    /**
     * Returns the next delivery dates, earliest first.
     *
     * @param schedule the schedule, required
     * @param from the first day to look at (inclusive), required
     * @param count how many dates to return, zero or more
     * @return up to {@code count} dates, skipping the skip date; fewer only if none are found within
     *         {@value #SEARCH_LIMIT_DAYS} days
     */
    @NonNull
    public static List<LocalDate> nextDeliveryDates(@NonNull Schedule schedule, @NonNull LocalDate from,
            int count) {
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(from, "from");
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0: " + count);
        }
        List<LocalDate> dates = new ArrayList<>();
        LocalDate day = from;
        for (int i = 0; i < SEARCH_LIMIT_DAYS && dates.size() < count; i++) {
            if (deliversOn(schedule, day)) {
                dates.add(day);
            }
            day = day.plusDays(1);
        }
        return List.copyOf(dates);
    }

    /**
     * Returns the first delivery date strictly after a date.
     *
     * @param schedule the schedule, required
     * @param date the day to start after (exclusive), required
     * @return the date, or empty if none within {@value #SEARCH_LIMIT_DAYS} days
     */
    @NonNull
    public static Optional<LocalDate> nextDeliveryAfter(@NonNull Schedule schedule, @NonNull LocalDate date) {
        return nextDeliveryDates(schedule, Objects.requireNonNull(date, "date").plusDays(1), 1).stream()
                .findFirst();
    }

    /**
     * Returns the first delivery date from a date on, inclusive.
     *
     * @param schedule the schedule, required
     * @param from the first day to look at, required
     * @return the date, or empty if none within {@value #SEARCH_LIMIT_DAYS} days
     */
    @NonNull
    public static Optional<LocalDate> nextDeliveryFrom(@NonNull Schedule schedule, @NonNull LocalDate from) {
        return nextDeliveryDates(schedule, from, 1).stream().findFirst();
    }

    /**
     * Finds the delivery that "Skip next" should skip: the first delivery date (the skip date
     * ignored) from today on that has no order yet. Today counts only while its window still starts
     * at least {@link SlotRules#LEAD_TIME} from now (otherwise the planner could not create it).
     *
     * @param schedule the schedule, required
     * @param now the current moment, required
     * @param datesWithOrders dates for which the schedule already has an order, required
     * @return the date, or empty if none within {@value #SEARCH_LIMIT_DAYS} days
     */
    @NonNull
    public static Optional<LocalDate> nextSkippableDate(@NonNull Schedule schedule, @NonNull Instant now,
            @NonNull Set<LocalDate> datesWithOrders) {
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(datesWithOrders, "datesWithOrders");
        LocalDate today = SlotRules.today(now);
        LocalDate day = today;
        for (int i = 0; i < SEARCH_LIMIT_DAYS; i++) {
            if (deliversIgnoringSkip(schedule, day) && !datesWithOrders.contains(day)
                    && (!day.equals(today) || windowStillAhead(schedule, day, now))) {
                return Optional.of(day);
            }
            day = day.plusDays(1);
        }
        return Optional.empty();
    }

    /**
     * Tells whether the schedule's window on a date starts at least the lead time after now.
     *
     * @param schedule the schedule, required
     * @param date the delivery date, required
     * @param now the current moment, required
     * @return true when the window can still be booked by time
     */
    static boolean windowStillAhead(Schedule schedule, LocalDate date, Instant now) {
        Instant start = SlotOption.of(date, schedule.getSlot()).getStart();
        return !start.isBefore(now.plus(SlotRules.LEAD_TIME));
    }

    private static long weeksFromStartWeek(LocalDate start, LocalDate date) {
        LocalDate startWeek = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate dateWeek = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return ChronoUnit.WEEKS.between(startWeek, dateWeek);
    }
}
