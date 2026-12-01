package com.h2ok.prannsss.app.domain.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class RecurrenceTest {

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    @Test
    public void weeklyMondayAndThursday() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
                .startDate(d(11, 30)).build();
        assertEquals(List.of(d(11, 30), d(12, 3), d(12, 7), d(12, 10)),
                Recurrence.nextDeliveryDates(s, d(11, 30), 4));
        assertFalse(Recurrence.deliversOn(s, d(12, 1)));
    }

    @Test
    public void nothingBeforeTheStartDate() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY)).startDate(d(12, 7)).build();
        assertFalse(Recurrence.deliversOn(s, d(11, 30)));
        assertTrue(Recurrence.deliversOn(s, d(12, 7)));
        assertEquals(List.of(d(12, 7), d(12, 14)), Recurrence.nextDeliveryDates(s, d(11, 1), 2));
    }

    @Test
    public void everyOtherWeekCountsFromTheStartDatesWeek() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
                .intervalWeeks(2).startDate(d(11, 30)).build();
        assertEquals(List.of(d(11, 30), d(12, 3), d(12, 14), d(12, 17), d(12, 28)),
                Recurrence.nextDeliveryDates(s, d(11, 30), 5));
        assertFalse(Recurrence.deliversOn(s, d(12, 7)));
        assertFalse(Recurrence.deliversOn(s, d(12, 10)));
    }

    @Test
    public void everyOtherWeekWithAMidWeekStart() {
        // Start Wednesday 2 Dec: the week of 30 Nov is "on", but Monday 30 Nov is before the start.
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
                .intervalWeeks(2).startDate(d(12, 2)).build();
        assertFalse(Recurrence.deliversOn(s, d(11, 30)));
        assertEquals(List.of(d(12, 3), d(12, 14), d(12, 17)), Recurrence.nextDeliveryDates(s, d(11, 30), 3));
    }

    @Test
    public void everyOtherWeekAcrossTheYearEnd() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.THURSDAY)).intervalWeeks(2)
                .startDate(d(12, 17)).build();
        assertEquals(List.of(LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 14)),
                Recurrence.nextDeliveryDates(s, d(12, 17), 3));
    }

    @Test
    public void theSkipDateIsLeftOutButOnlyThatOne() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
                .startDate(d(11, 1)).skipDate(d(12, 3)).build();
        assertFalse(Recurrence.deliversOn(s, d(12, 3)));
        assertTrue(Recurrence.deliversIgnoringSkip(s, d(12, 3)));
        assertEquals(List.of(d(11, 30), d(12, 7)), Recurrence.nextDeliveryDates(s, d(11, 30), 2));
    }

    @Test
    public void futureStartDate() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.FRIDAY)).startDate(d(12, 25)).build();
        assertEquals(Optional.of(d(12, 25)), Recurrence.nextDeliveryAfter(s, d(11, 30)));
        assertEquals(Optional.of(d(1, 1).withYear(2027)), Recurrence.nextDeliveryAfter(s, d(12, 25)));
    }

    @Test
    public void nextDeliveryFromIsInclusiveAndAfterIsNot() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.MONDAY);
        assertEquals(Optional.of(d(11, 30)), Recurrence.nextDeliveryFrom(s, d(11, 30)));
        assertEquals(Optional.of(d(12, 7)), Recurrence.nextDeliveryAfter(s, d(11, 30)));
    }

    @Test
    public void nextSkippableDateSkipsDatesWithOrdersAndIgnoresAnEarlierSkip() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY))
                .skipDate(d(12, 1)).build();
        // Today Monday 30 Nov 09:00, window 10-12 still ahead: today is skippable.
        assertEquals(Optional.of(d(11, 30)), Recurrence.nextSkippableDate(s, ScheduleFixtures.NOW, Set.of()));
        // Today already has an order: next is Tuesday, even though it is the current skip date.
        assertEquals(Optional.of(d(12, 1)),
                Recurrence.nextSkippableDate(s, ScheduleFixtures.NOW, Set.of(d(11, 30))));
        assertEquals(Optional.of(d(12, 7)),
                Recurrence.nextSkippableDate(s, ScheduleFixtures.NOW, Set.of(d(11, 30), d(12, 1))));
    }

    @Test
    public void todayIsNotSkippableOnceItsWindowIsTooSoon() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.MONDAY);
        java.time.Instant late = java.time.Instant.parse("2026-11-30T01:45:00Z"); // 09:45 Manila, window 10:00
        assertEquals(Optional.of(d(12, 7)), Recurrence.nextSkippableDate(s, late, Set.of()));
    }
}
