package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalTime;
import org.junit.Test;

public class TimeRangeTest {

    private static final TimeRange NINE_TO_FIVE = new TimeRange(LocalTime.of(8, 0), LocalTime.of(17, 0));

    @Test
    public void startIsInclusiveEndIsExclusive() {
        assertTrue(NINE_TO_FIVE.contains(LocalTime.of(8, 0)));
        assertTrue(NINE_TO_FIVE.contains(LocalTime.of(16, 59)));
        assertFalse(NINE_TO_FIVE.contains(LocalTime.of(17, 0)));
        assertFalse(NINE_TO_FIVE.contains(LocalTime.of(7, 59)));
    }

    @Test
    public void displayUsesEnDash() {
        assertEquals("08:00–17:00", NINE_TO_FIVE.display());
    }

    @Test
    public void rejectsEndNotAfterStart() {
        try {
            new TimeRange(LocalTime.of(10, 0), LocalTime.of(10, 0));
            throw new AssertionError("equal start and end must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            new TimeRange(LocalTime.of(12, 0), LocalTime.of(9, 0));
            throw new AssertionError("reversed range must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void equalityByValue() {
        assertEquals(NINE_TO_FIVE, new TimeRange(LocalTime.of(8, 0), LocalTime.of(17, 0)));
        assertEquals(NINE_TO_FIVE.hashCode(), new TimeRange(LocalTime.of(8, 0), LocalTime.of(17, 0)).hashCode());
    }
}
