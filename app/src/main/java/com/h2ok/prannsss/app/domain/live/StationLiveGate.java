package com.h2ok.prannsss.app.domain.live;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Decides whether the "Station is live" service may run at a moment: the owner keeps it switched on,
 * did not press "Stop for today", and it is the station's opening time (the lunch break counts as
 * open, so the notification does not blink off at noon). Pure Java.
 */
public final class StationLiveGate {

    /** The station's time zone; "today" and the opening hours use it. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Manila");

    private StationLiveGate() {
    }

    /**
     * Tells whether the service may run now.
     *
     * @param settings the station settings, required
     * @param switchedOn whether "Keep station live while open" is on
     * @param stoppedFor the day "Stop for today" was last pressed, or null if never
     * @param now the local date and time in {@link #ZONE}, required
     * @return true when the service should be running
     */
    public static boolean shouldRun(@NonNull StationSettings settings, boolean switchedOn,
            @Nullable LocalDate stoppedFor, @NonNull LocalDateTime now) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(now, "now");
        if (!switchedOn || now.toLocalDate().equals(stoppedFor)) {
            return false;
        }
        return isWithinOpeningHours(settings, now);
    }

    /**
     * Tells whether a moment lies inside the opening hours of its day, ignoring the lunch break. A day
     * the owner closed with the "closed today" override never counts.
     *
     * @param settings the station settings, required
     * @param now the local date and time in {@link #ZONE}, required
     * @return true when the station is between its opening and closing time
     */
    public static boolean isWithinOpeningHours(@NonNull StationSettings settings, @NonNull LocalDateTime now) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(now, "now");
        if (settings.getOpenOverride() == StationSettings.OpenOverride.CLOSED_TODAY
                && now.toLocalDate().equals(settings.getOverrideDate())) {
            return false;
        }
        DayHours day = settings.getHours().get(now.getDayOfWeek());
        return day.isOpen() && day.getHours().contains(now.toLocalTime());
    }
}
