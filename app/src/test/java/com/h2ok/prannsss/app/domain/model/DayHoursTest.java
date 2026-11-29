package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalTime;
import org.junit.Test;

public class DayHoursTest {

    @Test
    public void closedDayHasNoHoursAndIsNeverOpen() {
        DayHours closed = DayHours.closed();
        assertFalse(closed.isOpen());
        assertNull(closed.getHours());
        assertNull(closed.getBreakTime());
        assertFalse(closed.isOpenAt(LocalTime.NOON));
    }

    @Test
    public void openDayUsesHoursAndSkipsBreak() {
        DayHours day = DayHours.of(LocalTime.of(8, 0), LocalTime.of(17, 0))
                .withBreak(LocalTime.of(12, 0), LocalTime.of(13, 0));
        assertTrue(day.isOpenAt(LocalTime.of(9, 0)));
        assertFalse(day.isOpenAt(LocalTime.of(12, 30)));
        assertTrue(day.isOpenAt(LocalTime.of(13, 0)));
        assertFalse(day.isOpenAt(LocalTime.of(17, 0)));
        assertFalse(day.isOpenAt(LocalTime.of(7, 0)));
    }

    @Test
    public void breakMustLieInsideHours() {
        DayHours day = DayHours.of(LocalTime.of(8, 0), LocalTime.of(17, 0));
        assertBreakRejected(day, LocalTime.of(7, 0), LocalTime.of(9, 0));
        assertBreakRejected(day, LocalTime.of(16, 0), LocalTime.of(18, 0));
    }

    @Test
    public void breakEdgesInsideHoursAreAccepted() {
        DayHours day = DayHours.of(LocalTime.of(8, 0), LocalTime.of(17, 0))
                .withBreak(LocalTime.of(8, 0), LocalTime.of(9, 0))
                .withBreak(LocalTime.of(16, 0), LocalTime.of(17, 0));
        assertEquals(LocalTime.of(16, 0), day.getBreakTime().getStart());
    }

    @Test(expected = IllegalStateException.class)
    public void cannotAddBreakToClosedDay() {
        DayHours.closed().withBreak(LocalTime.NOON, LocalTime.of(13, 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void openTimeMustBeBeforeClose() {
        DayHours.of(LocalTime.of(17, 0), LocalTime.of(8, 0));
    }

    @Test
    public void equalityIncludesBreak() {
        DayHours plain = DayHours.of(LocalTime.of(8, 0), LocalTime.of(17, 0));
        DayHours withBreak = plain.withBreak(LocalTime.NOON, LocalTime.of(13, 0));
        assertFalse(plain.equals(withBreak));
        assertEquals(plain, DayHours.of(LocalTime.of(8, 0), LocalTime.of(17, 0)));
        assertEquals(DayHours.closed(), DayHours.closed());
    }

    private static void assertBreakRejected(DayHours day, LocalTime start, LocalTime end) {
        try {
            day.withBreak(start, end);
            throw new AssertionError("break " + start + "-" + end + " outside hours must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
