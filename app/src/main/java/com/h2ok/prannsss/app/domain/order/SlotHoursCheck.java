package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.TimeRange;

import java.time.DayOfWeek;
import java.util.Objects;

/**
 * Tells whether a delivery window can ever be offered: it must fit inside the opening hours (and
 * miss the break) of at least one open weekday. The owner's slot editor shows a warning when not.
 * No Android dependencies.
 */
public final class SlotHoursCheck {

    private SlotHoursCheck() {
    }

    /**
     * Checks a window against the weekly hours.
     *
     * @param settings the station settings, required
     * @param slot the window, required
     * @return true when at least one open day can offer the window
     */
    public static boolean fitsSomeOpenDay(@NonNull StationSettings settings,
            @NonNull DeliverySlot slot) {
        Objects.requireNonNull(settings, "settings");
        TimeRange window = Objects.requireNonNull(slot, "slot").getRange();
        for (DayOfWeek day : DayOfWeek.values()) {
            DayHours hours = settings.getHours().get(day);
            if (hours.isOpen() && fits(hours, window)) {
                return true;
            }
        }
        return false;
    }

    private static boolean fits(DayHours day, TimeRange window) {
        TimeRange open = day.getHours();
        if (window.getStart().isBefore(open.getStart()) || window.getEnd().isAfter(open.getEnd())) {
            return false;
        }
        TimeRange pause = day.getBreakTime();
        return pause == null || !(window.getStart().isBefore(pause.getEnd())
                && window.getEnd().isAfter(pause.getStart()));
    }
}
