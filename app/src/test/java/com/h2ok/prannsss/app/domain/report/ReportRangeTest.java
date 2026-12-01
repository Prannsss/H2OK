package com.h2ok.prannsss.app.domain.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

public class ReportRangeTest {

    @Test
    public void dayStartsAtManilaMidnightAndEndsAtTheNext() {
        ReportRange range = ReportRange.day(LocalDate.of(2026, 12, 1));
        assertEquals(Instant.parse("2026-11-30T16:00:00Z"), range.getStart());
        assertEquals(Instant.parse("2026-12-01T16:00:00Z"), range.getEnd());
        assertEquals(1, range.getDayCount());
    }

    @Test
    public void midnightEdgesAreInclusiveAtTheStartAndExclusiveAtTheEnd() {
        ReportRange range = ReportRange.day(LocalDate.of(2026, 12, 1));
        assertTrue(range.contains(Instant.parse("2026-11-30T16:00:00Z")));
        assertTrue(range.contains(Instant.parse("2026-12-01T15:59:59Z")));
        assertFalse(range.contains(Instant.parse("2026-11-30T15:59:59Z")));
        assertFalse(range.contains(Instant.parse("2026-12-01T16:00:00Z")));
    }

    @Test
    public void lateEveningInManilaIsStillThatDayEvenThoughUtcIsEarlier() {
        ReportRange range = ReportRange.day(LocalDate.of(2026, 12, 1));
        // 2026-12-01 23:30 in Manila is 15:30 UTC the same day; 00:30 Manila the next day is 16:30 UTC.
        assertTrue(range.contains(Instant.parse("2026-12-01T15:30:00Z")));
        assertFalse(range.contains(Instant.parse("2026-12-01T16:30:00Z")));
        // 2026-12-01 00:30 in Manila is 2026-11-30 16:30 UTC.
        assertTrue(range.contains(Instant.parse("2026-11-30T16:30:00Z")));
    }

    @Test
    public void weekStartsOnMondayWhateverDayIsGiven() {
        // 2026-11-30 is a Monday; every day up to Sunday 2026-12-06 is in that week.
        for (int i = 0; i < 7; i++) {
            ReportRange range = ReportRange.week(LocalDate.of(2026, 11, 30).plusDays(i));
            assertEquals(LocalDate.of(2026, 11, 30), range.getStartDate());
            assertEquals(DayOfWeek.MONDAY, range.getStartDate().getDayOfWeek());
            assertEquals(LocalDate.of(2026, 12, 6), range.getEndDate());
            assertEquals(7, range.getDayCount());
        }
    }

    @Test
    public void sundayBelongsToTheWeekThatStartedSixDaysEarlier() {
        ReportRange range = ReportRange.week(LocalDate.of(2026, 12, 6));
        assertEquals(LocalDate.of(2026, 11, 30), range.getStartDate());
        assertEquals(ReportRange.week(LocalDate.of(2026, 12, 7)).getStartDate(), LocalDate.of(2026, 12, 7));
    }

    @Test
    public void weekCanCrossAMonthAndAYear() {
        // Wednesday 2026-12-30 -> Monday 2026-12-28 to Sunday 2027-01-03.
        ReportRange range = ReportRange.week(LocalDate.of(2026, 12, 30));
        assertEquals(LocalDate.of(2026, 12, 28), range.getStartDate());
        assertEquals(LocalDate.of(2027, 1, 3), range.getEndDate());
        assertEquals(Instant.parse("2026-12-27T16:00:00Z"), range.getStart());
        assertEquals(Instant.parse("2027-01-03T16:00:00Z"), range.getEnd());
        assertTrue(range.containsDate(LocalDate.of(2027, 1, 1)));
    }

    @Test
    public void monthLengthsIncludeLeapFebruary() {
        assertEquals(31, ReportRange.month(YearMonth.of(2026, 12)).getDayCount());
        assertEquals(30, ReportRange.month(YearMonth.of(2026, 11)).getDayCount());
        assertEquals(28, ReportRange.month(YearMonth.of(2027, 2)).getDayCount());
        ReportRange february = ReportRange.month(YearMonth.of(2028, 2));
        assertEquals(29, february.getDayCount());
        assertEquals(LocalDate.of(2028, 2, 29), february.getEndDate());
        assertEquals(Instant.parse("2028-02-29T16:00:00Z"), february.getEnd());
    }

    @Test
    public void customRangeIncludesBothEndDates() {
        ReportRange range = ReportRange.custom(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 30));
        assertEquals(7, range.getDayCount());
        assertTrue(range.containsDate(LocalDate.of(2026, 11, 24)));
        assertTrue(range.containsDate(LocalDate.of(2026, 11, 30)));
        assertFalse(range.containsDate(LocalDate.of(2026, 12, 1)));
        assertEquals(Instant.parse("2026-11-30T16:00:00Z"), range.getEnd());
    }

    @Test
    public void customRangeOfOneDayIsAllowed() {
        LocalDate day = LocalDate.of(2026, 12, 1);
        assertEquals(1, ReportRange.custom(day, day).getDayCount());
    }

    @Test
    public void customRangeFromAfterToIsRefused() {
        ReportRangeException e = assertThrows(ReportRangeException.class,
                () -> ReportRange.custom(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)));
        assertEquals(ReportRangeException.Problem.FROM_AFTER_TO, e.getProblem());
    }

    @Test
    public void customRangeIsAtMost366Days() {
        LocalDate from = LocalDate.of(2027, 1, 1);
        assertEquals(366, ReportRange.custom(from, from.plusDays(365)).getDayCount());
        ReportRangeException e = assertThrows(ReportRangeException.class,
                () -> ReportRange.custom(from, from.plusDays(366)));
        assertEquals(ReportRangeException.Problem.TOO_LONG, e.getProblem());
    }

    @Test
    public void previousAndNextStepByTheKind() {
        ReportRange day = ReportRange.day(LocalDate.of(2026, 12, 1));
        assertEquals(ReportRange.day(LocalDate.of(2026, 11, 30)), day.previous());
        assertEquals(ReportRange.day(LocalDate.of(2026, 12, 2)), day.next());

        ReportRange week = ReportRange.week(LocalDate.of(2026, 12, 1));
        assertEquals(ReportRange.week(LocalDate.of(2026, 11, 23)), week.previous());
        assertEquals(ReportRange.week(LocalDate.of(2026, 12, 7)), week.next());

        ReportRange month = ReportRange.month(YearMonth.of(2026, 12));
        assertEquals(ReportRange.month(YearMonth.of(2026, 11)), month.previous());
        assertEquals(ReportRange.month(YearMonth.of(2027, 1)), month.next());
        assertEquals(ReportRange.month(YearMonth.of(2028, 2)),
                ReportRange.month(YearMonth.of(2028, 1)).next());
    }

    @Test
    public void nextRangeStartsWhereTheOneBeforeEnds() {
        ReportRange month = ReportRange.month(YearMonth.of(2026, 12));
        assertEquals(month.getEnd(), month.next().getStart());
        ReportRange week = ReportRange.week(LocalDate.of(2026, 12, 30));
        assertEquals(week.getEnd(), week.next().getStart());
    }

    @Test
    public void customRangeCannotStep() {
        ReportRange custom = ReportRange.custom(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3));
        assertFalse(custom.canStep());
        assertThrows(IllegalStateException.class, custom::previous);
        assertThrows(IllegalStateException.class, custom::next);
        assertTrue(ReportRange.day(LocalDate.of(2026, 12, 1)).canStep());
    }

    @Test
    public void equalityIncludesTheKind() {
        LocalDate day = LocalDate.of(2026, 12, 1);
        assertEquals(ReportRange.day(day), ReportRange.day(day));
        assertEquals(ReportRange.day(day).hashCode(), ReportRange.day(day).hashCode());
        assertNotEquals(ReportRange.day(day), ReportRange.custom(day, day));
    }
}
