package com.h2ok.prannsss.app.domain.model;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Opening hours for all seven weekdays. Immutable. */
public final class WeeklyHours {

    private static final LocalTime WEEKDAY_OPEN = LocalTime.of(8, 0);
    private static final LocalTime WEEKDAY_CLOSE = LocalTime.of(17, 0);
    private static final LocalTime LUNCH_START = LocalTime.of(12, 0);
    private static final LocalTime LUNCH_END = LocalTime.of(13, 0);

    private final Map<DayOfWeek, DayHours> days;

    private WeeklyHours(Map<DayOfWeek, DayHours> days) {
        this.days = Collections.unmodifiableMap(new EnumMap<>(days));
    }

    /**
     * Builds the hours from a map with an entry for every weekday.
     *
     * @param days one {@link DayHours} per {@link DayOfWeek}
     * @return the immutable weekly hours
     * @throws NullPointerException if the map or any value is null
     * @throws IllegalArgumentException if a weekday is missing
     */
    public static WeeklyHours of(Map<DayOfWeek, DayHours> days) {
        Objects.requireNonNull(days, "days");
        EnumMap<DayOfWeek, DayHours> copy = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            DayHours hours = days.get(day);
            if (hours == null) {
                throw new IllegalArgumentException("Missing hours for " + day);
            }
            copy.put(day, hours);
        }
        return new WeeklyHours(copy);
    }

    /**
     * Returns the seed hours: Monday to Friday 08:00–17:00 with a 12:00–13:00 break, weekends closed.
     *
     * @return the default weekly hours
     */
    public static WeeklyHours defaults() {
        EnumMap<DayOfWeek, DayHours> map = new EnumMap<>(DayOfWeek.class);
        DayHours weekday = DayHours.of(WEEKDAY_OPEN, WEEKDAY_CLOSE).withBreak(LUNCH_START, LUNCH_END);
        for (DayOfWeek day : DayOfWeek.values()) {
            map.put(day, day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY
                    ? DayHours.closed()
                    : weekday);
        }
        return new WeeklyHours(map);
    }

    /**
     * Returns the hours for one weekday.
     *
     * @param day the weekday, not null
     * @return the day's hours
     * @throws NullPointerException if {@code day} is null
     */
    public DayHours get(DayOfWeek day) {
        Objects.requireNonNull(day, "day");
        return days.get(day);
    }

    /**
     * Returns a copy with one weekday replaced. This object is not changed.
     *
     * @param day the weekday to replace, not null
     * @param hours the new hours for that day, not null
     * @return a new weekly hours instance
     * @throws NullPointerException if an argument is null
     */
    public WeeklyHours with(DayOfWeek day, DayHours hours) {
        Objects.requireNonNull(day, "day");
        Objects.requireNonNull(hours, "hours");
        EnumMap<DayOfWeek, DayHours> copy = new EnumMap<>(days);
        copy.put(day, hours);
        return new WeeklyHours(copy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WeeklyHours)) {
            return false;
        }
        return days.equals(((WeeklyHours) o).days);
    }

    @Override
    public int hashCode() {
        return days.hashCode();
    }

    @Override
    public String toString() {
        return "WeeklyHours" + days;
    }
}
