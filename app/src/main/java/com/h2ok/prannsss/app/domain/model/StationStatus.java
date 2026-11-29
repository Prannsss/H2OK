package com.h2ok.prannsss.app.domain.model;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Objects;

/** Works out whether the station is open at a given moment. Pure Java, no state. */
public final class StationStatus {

    private StationStatus() {
    }

    /**
     * Tells whether the station is open at a local date and time.
     *
     * <p>The station is closed when the {@code CLOSED_TODAY} override applies to that date. Otherwise
     * the weekly hours for that weekday decide, with the lunch break excluded.
     *
     * @param settings the station settings, not null
     * @param now the local date and time in the station's zone, not null
     * @return true if the station is taking orders at that moment
     * @throws NullPointerException if an argument is null
     */
    public static boolean isOpen(StationSettings settings, LocalDateTime now) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(now, "now");
        if (settings.getOpenOverride() == StationSettings.OpenOverride.CLOSED_TODAY
                && now.toLocalDate().equals(settings.getOverrideDate())) {
            return false;
        }
        DayOfWeek day = now.getDayOfWeek();
        return settings.getHours().get(day).isOpenAt(now.toLocalTime());
    }
}
