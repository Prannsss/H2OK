package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.WeeklyHours;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class StationStatusCalculatorTest {

    // 2026-12-02 is a Wednesday, 2026-12-04 a Friday, 2026-12-05 a Saturday.
    private final StationSettings defaults = StationSettings.defaults();

    private static LocalDateTime at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute);
    }

    @Test
    public void openBeforeBreakAnnouncesTheBreak() {
        StationStatusUi status = StationStatusCalculator.evaluate(defaults, at(2, 10, 0));

        assertEquals(StationStatusUi.State.OPEN, status.getState());
        assertEquals(StationStatusUi.Change.BREAK_STARTS, status.getChange());
        assertEquals(LocalTime.of(12, 0), status.getChangeTime());
    }

    @Test
    public void openAfterBreakAnnouncesClosing() {
        StationStatusUi status = StationStatusCalculator.evaluate(defaults, at(2, 14, 0));

        assertEquals(StationStatusUi.State.OPEN, status.getState());
        assertEquals(StationStatusUi.Change.CLOSES, status.getChange());
        assertEquals(LocalTime.of(17, 0), status.getChangeTime());
    }

    @Test
    public void duringTheBreakItReopens() {
        StationStatusUi status = StationStatusCalculator.evaluate(defaults, at(2, 12, 30));

        assertEquals(StationStatusUi.State.ON_BREAK, status.getState());
        assertEquals(StationStatusUi.Change.REOPENS, status.getChange());
        assertEquals(LocalTime.of(13, 0), status.getChangeTime());
    }

    @Test
    public void breakThatEndsAtClosingTimeLeadsToTheNextOpening() {
        StationSettings settings = withDay(DayOfWeek.WEDNESDAY, DayHours
                .of(LocalTime.of(8, 0), LocalTime.of(17, 0))
                .withBreak(LocalTime.of(16, 0), LocalTime.of(17, 0)));

        StationStatusUi status = StationStatusCalculator.evaluate(settings, at(2, 16, 30));

        assertEquals(StationStatusUi.State.ON_BREAK, status.getState());
        assertEquals(StationStatusUi.Change.OPENS, status.getChange());
        assertEquals(DayOfWeek.THURSDAY, status.getChangeDay());
        assertEquals(1, status.getDaysAhead());
    }

    @Test
    public void beforeOpeningItOpensToday() {
        StationStatusUi status = StationStatusCalculator.evaluate(defaults, at(2, 6, 0));

        assertEquals(StationStatusUi.State.CLOSED, status.getState());
        assertEquals(StationStatusUi.Change.OPENS, status.getChange());
        assertEquals(LocalTime.of(8, 0), status.getChangeTime());
        assertEquals(0, status.getDaysAhead());
    }

    @Test
    public void afterClosingOnFridayItOpensOnMonday() {
        StationStatusUi status = StationStatusCalculator.evaluate(defaults, at(4, 18, 0));

        assertEquals(StationStatusUi.State.CLOSED, status.getState());
        assertEquals(DayOfWeek.MONDAY, status.getChangeDay());
        assertEquals(3, status.getDaysAhead());
    }

    @Test
    public void onAClosedSaturdayItOpensOnMonday() {
        StationStatusUi status = StationStatusCalculator.evaluate(defaults, at(5, 10, 0));

        assertEquals(StationStatusUi.State.CLOSED, status.getState());
        assertEquals(DayOfWeek.MONDAY, status.getChangeDay());
        assertEquals(2, status.getDaysAhead());
    }

    @Test
    public void closedTodayOverrideSkipsToTomorrowEvenBeforeOpening() {
        StationSettings settings = defaults.toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(LocalDate.of(2026, 12, 2)).build();

        StationStatusUi status = StationStatusCalculator.evaluate(settings, at(2, 6, 0));

        assertEquals(StationStatusUi.State.CLOSED_TODAY, status.getState());
        assertEquals(DayOfWeek.THURSDAY, status.getChangeDay());
        assertEquals(1, status.getDaysAhead());
    }

    @Test
    public void weekWithoutOpenDaysHasNoNextChange() {
        WeeklyHours allClosed = defaults.getHours();
        for (DayOfWeek day : DayOfWeek.values()) {
            allClosed = allClosed.with(day, DayHours.closed());
        }
        StationSettings settings = defaults.toBuilder().hours(allClosed).build();

        StationStatusUi status = StationStatusCalculator.evaluate(settings, at(2, 10, 0));

        assertEquals(StationStatusUi.State.CLOSED, status.getState());
        assertEquals(StationStatusUi.Change.NONE, status.getChange());
        assertNull(status.getChangeTime());
    }

    private StationSettings withDay(DayOfWeek day, DayHours hours) {
        return defaults.toBuilder().hours(defaults.getHours().with(day, hours)).build();
    }
}
