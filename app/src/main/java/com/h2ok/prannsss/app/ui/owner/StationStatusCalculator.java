package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.StationStatus;
import com.h2ok.prannsss.app.domain.model.TimeRange;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/** Works out the live status of the station and its next change. No Android dependencies. */
public final class StationStatusCalculator {

    private static final int DAYS_IN_WEEK = 7;

    private StationStatusCalculator() {
    }

    /**
     * Evaluates the station at a moment.
     *
     * @param settings the saved settings
     * @param now the current local date and time
     * @return the status
     */
    @NonNull
    public static StationStatusUi evaluate(@NonNull StationSettings settings,
            @NonNull LocalDateTime now) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(now, "now");
        LocalDate today = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        DayHours todayHours = settings.getHours().get(now.getDayOfWeek());
        boolean overridden = isClosedOn(settings, today);

        if (StationStatus.isOpen(settings, now)) {
            return openStatus(todayHours, time, now.getDayOfWeek());
        }
        if (overridden) {
            return closedStatus(StationStatusUi.State.CLOSED_TODAY, settings, now, true);
        }
        TimeRange pause = todayHours.getBreakTime();
        if (todayHours.isOpen() && pause != null && pause.contains(time)
                && todayHours.getHours().contains(time)) {
            if (pause.getEnd().isBefore(todayHours.getHours().getEnd())) {
                return new StationStatusUi(StationStatusUi.State.ON_BREAK,
                        StationStatusUi.Change.REOPENS, pause.getEnd(), now.getDayOfWeek(), 0);
            }
            return closedStatus(StationStatusUi.State.ON_BREAK, settings, now, true);
        }
        return closedStatus(StationStatusUi.State.CLOSED, settings, now, false);
    }

    private static StationStatusUi openStatus(DayHours hours, LocalTime time, DayOfWeek day) {
        TimeRange pause = hours.getBreakTime();
        if (pause != null && time.isBefore(pause.getStart())) {
            return new StationStatusUi(StationStatusUi.State.OPEN,
                    StationStatusUi.Change.BREAK_STARTS, pause.getStart(), day, 0);
        }
        return new StationStatusUi(StationStatusUi.State.OPEN, StationStatusUi.Change.CLOSES,
                hours.getHours().getEnd(), day, 0);
    }

    private static StationStatusUi closedStatus(StationStatusUi.State state,
            StationSettings settings, LocalDateTime now, boolean skipToday) {
        LocalDate today = now.toLocalDate();
        DayHours todayHours = settings.getHours().get(now.getDayOfWeek());
        if (!skipToday && todayHours.isOpen()
                && now.toLocalTime().isBefore(todayHours.getHours().getStart())) {
            return new StationStatusUi(state, StationStatusUi.Change.OPENS,
                    todayHours.getHours().getStart(), now.getDayOfWeek(), 0);
        }
        for (int ahead = 1; ahead <= DAYS_IN_WEEK; ahead++) {
            LocalDate date = today.plusDays(ahead);
            DayHours hours = settings.getHours().get(date.getDayOfWeek());
            if (hours.isOpen() && !isClosedOn(settings, date)) {
                return new StationStatusUi(state, StationStatusUi.Change.OPENS,
                        hours.getHours().getStart(), date.getDayOfWeek(), ahead);
            }
        }
        return new StationStatusUi(state, StationStatusUi.Change.NONE, null, null, 0);
    }

    private static boolean isClosedOn(StationSettings settings, LocalDate date) {
        return settings.getOpenOverride() == StationSettings.OpenOverride.CLOSED_TODAY
                && date.equals(settings.getOverrideDate());
    }
}
