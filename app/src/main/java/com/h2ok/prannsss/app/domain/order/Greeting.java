package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Objects;

/**
 * The Home greeting: a part of the day plus the buyer's first name, for example "Good morning,
 * Maria". The text itself lives in {@code strings.xml}; this class only decides which part of the
 * day it is, in station time ({@link SlotRules#STATION_ZONE}). Immutable.
 *
 * <p>Morning is 05:00 to 11:59, afternoon 12:00 to 17:59, evening 18:00 to 04:59.
 */
public final class Greeting {

    /** The part of the day. */
    public enum Period {
        /** 05:00 to 11:59. */
        MORNING,
        /** 12:00 to 17:59. */
        AFTERNOON,
        /** 18:00 to 04:59. */
        EVENING
    }

    private static final LocalTime MORNING_START = LocalTime.of(5, 0);
    private static final LocalTime AFTERNOON_START = LocalTime.of(12, 0);
    private static final LocalTime EVENING_START = LocalTime.of(18, 0);

    private final Period period;
    private final String firstName;

    private Greeting(Period period, String firstName) {
        this.period = period;
        this.firstName = firstName;
    }

    /**
     * Creates the greeting for a moment and a name.
     *
     * @param now the current instant, required
     * @param firstName the first name, required; may be empty
     * @return the greeting
     */
    @NonNull
    public static Greeting of(@NonNull Instant now, @NonNull String firstName) {
        return new Greeting(periodAt(now), Objects.requireNonNull(firstName, "firstName").trim());
    }

    /**
     * Creates the greeting for a moment and a user.
     *
     * @param now the current instant, required
     * @param profile the signed-in user, required
     * @return the greeting with the user's first name
     */
    @NonNull
    public static Greeting of(@NonNull Instant now, @NonNull UserProfile profile) {
        return of(now, Objects.requireNonNull(profile, "profile").firstName());
    }

    /**
     * Returns the part of the day at a moment.
     *
     * @param now the current instant, required
     * @return the period in station time
     */
    @NonNull
    public static Period periodAt(@NonNull Instant now) {
        return periodAt(Objects.requireNonNull(now, "now").atZone(SlotRules.STATION_ZONE).toLocalTime());
    }

    /**
     * Returns the part of the day at a local time.
     *
     * @param time the station-local time, required
     * @return the period
     */
    @NonNull
    public static Period periodAt(@NonNull LocalTime time) {
        Objects.requireNonNull(time, "time");
        if (!time.isBefore(EVENING_START) || time.isBefore(MORNING_START)) {
            return Period.EVENING;
        }
        return time.isBefore(AFTERNOON_START) ? Period.MORNING : Period.AFTERNOON;
    }

    /**
     * Returns the part of the day.
     *
     * @return the period
     */
    @NonNull
    public Period getPeriod() {
        return period;
    }

    /**
     * Returns the first name.
     *
     * @return the name, empty when the user has none
     */
    @NonNull
    public String getFirstName() {
        return firstName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Greeting)) {
            return false;
        }
        Greeting other = (Greeting) o;
        return period == other.period && firstName.equals(other.firstName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(period, firstName);
    }

    @Override
    public String toString() {
        return "Greeting{" + period + ", " + firstName + '}';
    }
}
