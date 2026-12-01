package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.StationStatus;
import com.h2ok.prannsss.app.domain.model.TimeRange;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Which delivery or pickup time slots a buyer may book. A slot on a date is offered when all of
 * these hold:
 * <ul>
 *   <li>the date is today or one of the next {@link #MAX_DAYS_AHEAD} days (decision D5);</li>
 *   <li>the window is one of the station's daily slots ({@code StationSettings.getSlots()});</li>
 *   <li>the station is open that day (weekly hours, no "closed today" override on that date) and
 *       the whole window lies inside opening hours and outside the break;</li>
 *   <li>the window starts at least {@link #LEAD_TIME} from now;</li>
 *   <li>for today only: the station is open right now.</li>
 * </ul>
 * All times are read in {@link #STATION_ZONE}. Stateless; the current time is always passed in.
 */
public final class SlotRules {

    /** The station's time zone (Asia/Manila); "today" and slot times use it. */
    public static final ZoneId STATION_ZONE = ZoneId.of("Asia/Manila");

    /** A slot must start at least this long from now. */
    public static final Duration LEAD_TIME = Duration.ofMinutes(30);

    /** How many days after today a slot can be booked (today plus 6 more). */
    public static final int MAX_DAYS_AHEAD = 6;

    /** Why a slot can or cannot be booked. */
    public enum Availability {
        /** The slot can be booked. */
        AVAILABLE,
        /** The date is before today. */
        DATE_IN_PAST,
        /** The date is more than {@link #MAX_DAYS_AHEAD} days ahead. */
        BEYOND_RANGE,
        /** The window is not one of the station's daily slots. */
        NOT_A_STATION_SLOT,
        /** The station is closed that day (weekly hours or the closed-today override). */
        STATION_CLOSED_THAT_DAY,
        /** The window is not fully inside opening hours, or overlaps the break. */
        OUTSIDE_HOURS,
        /** Today, but the station is closed right now. */
        STATION_CLOSED_NOW,
        /** The window starts sooner than {@link #LEAD_TIME} from now (or already began). */
        TOO_SOON
    }

    private SlotRules() {
    }

    /**
     * Returns today's date at the station.
     *
     * @param now the current instant, required
     * @return the date in {@link #STATION_ZONE}
     */
    @NonNull
    public static LocalDate today(@NonNull Instant now) {
        return Objects.requireNonNull(now, "now").atZone(STATION_ZONE).toLocalDate();
    }

    /**
     * Returns the dates a buyer may pick from: today through today plus {@link #MAX_DAYS_AHEAD}.
     *
     * @param now the current instant, required
     * @return seven dates, earliest first
     */
    @NonNull
    public static List<LocalDate> bookableDates(@NonNull Instant now) {
        LocalDate today = today(now);
        List<LocalDate> dates = new ArrayList<>();
        for (int i = 0; i <= MAX_DAYS_AHEAD; i++) {
            dates.add(today.plusDays(i));
        }
        return List.copyOf(dates);
    }

    /**
     * Returns the bookable dates that have at least one offered slot, so a date picker can hide
     * closed days.
     *
     * @param settings the station settings, required
     * @param now the current instant, required
     * @return dates, earliest first
     */
    @NonNull
    public static List<LocalDate> datesWithSlots(@NonNull StationSettings settings, @NonNull Instant now) {
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date : bookableDates(now)) {
            if (!offeredSlots(settings, date, now).isEmpty()) {
                dates.add(date);
            }
        }
        return List.copyOf(dates);
    }

    /**
     * Returns the slots a buyer can book on a date.
     *
     * @param settings the station settings, required
     * @param date the day, required
     * @param now the current instant, required
     * @return the offered slots in time order; empty when the date is out of range, the station is
     *         closed, or nothing is left
     */
    @NonNull
    public static List<SlotOption> offeredSlots(@NonNull StationSettings settings, @NonNull LocalDate date,
            @NonNull Instant now) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(now, "now");
        List<SlotOption> offered = new ArrayList<>();
        for (DeliverySlot slot : sorted(settings.getSlots())) {
            SlotOption option = SlotOption.of(date, slot);
            if (availability(settings, option, now) == Availability.AVAILABLE) {
                offered.add(option);
            }
        }
        return List.copyOf(offered);
    }

    /**
     * Checks one slot and says why it cannot be booked.
     *
     * @param settings the station settings, required
     * @param option the date and window, required
     * @param now the current instant, required
     * @return {@link Availability#AVAILABLE} or the first rule that fails
     */
    @NonNull
    public static Availability availability(@NonNull StationSettings settings, @NonNull SlotOption option,
            @NonNull Instant now) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(option, "option");
        Objects.requireNonNull(now, "now");
        LocalDate today = today(now);
        LocalDate date = option.getDate();
        if (date.isBefore(today)) {
            return Availability.DATE_IN_PAST;
        }
        if (date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            return Availability.BEYOND_RANGE;
        }
        Availability dayCheck = dayAvailability(settings, option);
        if (dayCheck != Availability.AVAILABLE) {
            return dayCheck;
        }
        if (date.equals(today)) {
            LocalDateTime local = LocalDateTime.ofInstant(now, STATION_ZONE);
            if (!StationStatus.isOpen(settings, local)) {
                return Availability.STATION_CLOSED_NOW;
            }
        }
        if (option.getStart().isBefore(now.plus(LEAD_TIME))) {
            return Availability.TOO_SOON;
        }
        return Availability.AVAILABLE;
    }

    /**
     * Checks only what depends on the date and the station's setup, not on the current time: the
     * window is one of the station's slots, the station is open that day (weekly hours and the
     * closed-today override) and the window lies inside opening hours and outside the break. Used
     * for scheduled orders, which are planned a day ahead.
     *
     * @param settings the station settings, required
     * @param option the date and window, required
     * @return {@link Availability#AVAILABLE}, {@link Availability#NOT_A_STATION_SLOT},
     *         {@link Availability#STATION_CLOSED_THAT_DAY} or {@link Availability#OUTSIDE_HOURS}
     */
    @NonNull
    public static Availability dayAvailability(@NonNull StationSettings settings, @NonNull SlotOption option) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(option, "option");
        LocalDate date = option.getDate();
        if (!settings.getSlots().contains(option.getSlot())) {
            return Availability.NOT_A_STATION_SLOT;
        }
        if (isClosedByOverride(settings, date)) {
            return Availability.STATION_CLOSED_THAT_DAY;
        }
        DayHours day = settings.getHours().get(date.getDayOfWeek());
        if (!day.isOpen()) {
            return Availability.STATION_CLOSED_THAT_DAY;
        }
        if (!isInsideHours(day, option.getSlot().getRange())) {
            return Availability.OUTSIDE_HOURS;
        }
        return Availability.AVAILABLE;
    }

    /**
     * Sorts delivery slots by start time and rejects overlaps; the owner's slot editor uses it
     * before saving.
     *
     * @param slots the daily windows, required (duplicates count as overlaps)
     * @return a new list in time order
     * @throws IllegalArgumentException if two windows overlap
     */
    @NonNull
    public static List<DeliverySlot> normalize(@NonNull List<DeliverySlot> slots) {
        List<DeliverySlot> sorted = sorted(Objects.requireNonNull(slots, "slots"));
        for (int i = 1; i < sorted.size(); i++) {
            TimeRange previous = sorted.get(i - 1).getRange();
            TimeRange current = sorted.get(i).getRange();
            if (current.getStart().isBefore(previous.getEnd())) {
                throw new IllegalArgumentException("Slots overlap: " + previous.display() + " and "
                        + current.display());
            }
        }
        return List.copyOf(sorted);
    }

    private static List<DeliverySlot> sorted(List<DeliverySlot> slots) {
        List<DeliverySlot> copy = new ArrayList<>(slots);
        copy.sort(Comparator.comparing((DeliverySlot s) -> s.getRange().getStart())
                .thenComparing(s -> s.getRange().getEnd()));
        return copy;
    }

    private static boolean isClosedByOverride(StationSettings settings, LocalDate date) {
        return settings.getOpenOverride() == StationSettings.OpenOverride.CLOSED_TODAY
                && date.equals(settings.getOverrideDate());
    }

    private static boolean isInsideHours(DayHours day, TimeRange window) {
        TimeRange hours = day.getHours();
        if (window.getStart().isBefore(hours.getStart()) || window.getEnd().isAfter(hours.getEnd())) {
            return false;
        }
        TimeRange pause = day.getBreakTime();
        return pause == null || !(window.getStart().isBefore(pause.getEnd())
                && window.getEnd().isAfter(pause.getStart()));
    }
}
