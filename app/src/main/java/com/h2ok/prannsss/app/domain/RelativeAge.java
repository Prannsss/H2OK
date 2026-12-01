package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * How long ago something happened, in the coarse steps a list shows: just now, minutes, hours
 * (same day), yesterday, or a date. Immutable.
 */
public final class RelativeAge {

    /** The step of the age. */
    public enum Unit { JUST_NOW, MINUTES, HOURS, YESTERDAY, DATE }

    private static final long MINUTES_PER_HOUR = 60L;

    private final Unit unit;
    private final int amount;

    private RelativeAge(Unit unit, int amount) {
        this.unit = unit;
        this.amount = amount;
    }

    /**
     * Works out the age.
     *
     * @param at when it happened, required
     * @param now the current moment, required
     * @param zone the zone that decides what "same day" and "yesterday" mean, required
     * @return the age; a moment in the future counts as just now
     */
    @NonNull
    public static RelativeAge of(@NonNull Instant at, @NonNull Instant now, @NonNull ZoneId zone) {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(zone, "zone");
        long minutes = Duration.between(at, now).toMinutes();
        if (minutes < 1) {
            return new RelativeAge(Unit.JUST_NOW, 0);
        }
        if (minutes < MINUTES_PER_HOUR) {
            return new RelativeAge(Unit.MINUTES, (int) minutes);
        }
        LocalDate day = at.atZone(zone).toLocalDate();
        LocalDate today = now.atZone(zone).toLocalDate();
        if (day.equals(today)) {
            return new RelativeAge(Unit.HOURS, (int) (minutes / MINUTES_PER_HOUR));
        }
        if (day.equals(today.minusDays(1))) {
            return new RelativeAge(Unit.YESTERDAY, 0);
        }
        return new RelativeAge(Unit.DATE, 0);
    }

    /**
     * Returns the step.
     *
     * @return the unit
     */
    @NonNull
    public Unit getUnit() {
        return unit;
    }

    /**
     * Returns the number of minutes or hours.
     *
     * @return the amount, 0 for the other units
     */
    public int getAmount() {
        return amount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RelativeAge)) {
            return false;
        }
        RelativeAge other = (RelativeAge) o;
        return unit == other.unit && amount == other.amount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(unit, amount);
    }

    @NonNull
    @Override
    public String toString() {
        return "RelativeAge{" + unit + " " + amount + '}';
    }
}
