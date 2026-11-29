package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.Test;

public class StationStatusTest {

    // 2026-12-01 is a Tuesday.
    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 1);
    private static final LocalDate SUNDAY = LocalDate.of(2026, 11, 29);

    private static LocalDateTime at(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute);
    }

    @Test
    public void openOnTuesdayMorning() {
        assertTrue(StationStatus.isOpen(StationSettings.defaults(), at(TUESDAY, 9, 0)));
    }

    @Test
    public void closedDuringLunchBreak() {
        assertFalse(StationStatus.isOpen(StationSettings.defaults(), at(TUESDAY, 12, 30)));
    }

    @Test
    public void openAgainAfterLunch() {
        assertTrue(StationStatus.isOpen(StationSettings.defaults(), at(TUESDAY, 13, 0)));
    }

    @Test
    public void closedAtClosingTimeBecauseEndIsExclusive() {
        assertFalse(StationStatus.isOpen(StationSettings.defaults(), at(TUESDAY, 17, 0)));
    }

    @Test
    public void closedOnSundayByDefault() {
        assertFalse(StationStatus.isOpen(StationSettings.defaults(), at(SUNDAY, 10, 0)));
    }

    @Test
    public void closedTodayOverrideClosesOnlyThatDate() {
        StationSettings closedToday = StationSettings.defaults().toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(TUESDAY)
                .build();
        assertFalse(StationStatus.isOpen(closedToday, at(TUESDAY, 9, 0)));
    }

    @Test
    public void overrideFromYesterdayDoesNotCloseToday() {
        StationSettings closedYesterday = StationSettings.defaults().toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(TUESDAY.minusDays(1))
                .build();
        assertTrue(StationStatus.isOpen(closedYesterday, at(TUESDAY, 9, 0)));
    }

    @Test
    public void saturdayHoursCanBeOpenedByOwner() {
        StationSettings settings = StationSettings.defaults().toBuilder()
                .hours(WeeklyHours.defaults().with(java.time.DayOfWeek.SATURDAY,
                        DayHours.of(java.time.LocalTime.of(8, 0), java.time.LocalTime.of(12, 0))))
                .build();
        assertTrue(StationStatus.isOpen(settings, at(SUNDAY.minusDays(1), 10, 0)));
        assertFalse(StationStatus.isOpen(settings, at(SUNDAY.minusDays(1), 12, 0)));
    }
}
