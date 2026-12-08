package com.h2ok.prannsss.app.domain.live;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * When the live service may run: opening hours (Asia/Manila), the switch, "Stop for today". The default
 * hours are Monday to Friday 08:00 to 17:00 with a 12:00 to 13:00 break and the weekend closed.
 */
public class StationLiveGateTest {

    private static final StationSettings SETTINGS = StationSettings.defaults();
    // 2026-12-08 is a Tuesday, 2026-12-12 a Saturday.
    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 8);
    private static final LocalDate WEDNESDAY = LocalDate.of(2026, 12, 9);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 12, 12);

    private static LocalDateTime at(LocalDate day, int hour, int minute) {
        return day.atTime(hour, minute);
    }

    @Test
    public void itRunsFromOpeningTimeUntilClosingTime() {
        assertFalse(StationLiveGate.shouldRun(SETTINGS, true, null, at(TUESDAY, 7, 59)));
        assertTrue(StationLiveGate.shouldRun(SETTINGS, true, null, at(TUESDAY, 8, 0)));
        assertTrue(StationLiveGate.shouldRun(SETTINGS, true, null, at(TUESDAY, 16, 59)));
        assertFalse(StationLiveGate.shouldRun(SETTINGS, true, null, at(TUESDAY, 17, 0)));
    }

    @Test
    public void theLunchBreakDoesNotStopIt() {
        assertTrue(StationLiveGate.shouldRun(SETTINGS, true, null, at(TUESDAY, 12, 30)));
    }

    @Test
    public void aClosedDayNeverRuns() {
        assertFalse(StationLiveGate.shouldRun(SETTINGS, true, null, at(SATURDAY, 10, 0)));
    }

    @Test
    public void theClosedTodayOverrideStopsItOnThatDateOnly() {
        StationSettings closed = SETTINGS.toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(TUESDAY)
                .build();

        assertFalse(StationLiveGate.shouldRun(closed, true, null, at(TUESDAY, 10, 0)));
        assertTrue(StationLiveGate.shouldRun(closed, true, null, at(WEDNESDAY, 10, 0)));
    }

    @Test
    public void switchedOffNeverRuns() {
        assertFalse(StationLiveGate.shouldRun(SETTINGS, false, null, at(TUESDAY, 10, 0)));
    }

    @Test
    public void stopForTodayHoldsAllDayAndEndsAtMidnight() {
        assertFalse(StationLiveGate.shouldRun(SETTINGS, true, TUESDAY, at(TUESDAY, 8, 0)));
        assertFalse(StationLiveGate.shouldRun(SETTINGS, true, TUESDAY, at(TUESDAY, 16, 0)));
        assertTrue(StationLiveGate.shouldRun(SETTINGS, true, TUESDAY, at(WEDNESDAY, 8, 0)));
    }

    @Test
    public void aStopFromAnEarlierDayDoesNotHoldToday() {
        assertTrue(StationLiveGate.shouldRun(SETTINGS, true, LocalDate.of(2026, 12, 1), at(TUESDAY, 9, 0)));
    }
}
