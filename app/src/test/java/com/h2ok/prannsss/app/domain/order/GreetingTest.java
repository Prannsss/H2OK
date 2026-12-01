package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalTime;

public class GreetingTest {

    @Test
    public void boundariesAreFiveTwelveAndSix() {
        assertEquals(Greeting.Period.EVENING, Greeting.periodAt(LocalTime.of(4, 59)));
        assertEquals(Greeting.Period.MORNING, Greeting.periodAt(LocalTime.of(5, 0)));
        assertEquals(Greeting.Period.MORNING, Greeting.periodAt(LocalTime.of(11, 59)));
        assertEquals(Greeting.Period.AFTERNOON, Greeting.periodAt(LocalTime.of(12, 0)));
        assertEquals(Greeting.Period.AFTERNOON, Greeting.periodAt(LocalTime.of(17, 59)));
        assertEquals(Greeting.Period.EVENING, Greeting.periodAt(LocalTime.of(18, 0)));
        assertEquals(Greeting.Period.EVENING, Greeting.periodAt(LocalTime.MIDNIGHT));
    }

    @Test
    public void usesManilaTimeNotUtc() {
        // 22:00Z is 06:00 the next morning in Manila.
        assertEquals(Greeting.Period.MORNING, Greeting.periodAt(Instant.parse("2026-11-29T22:00:00Z")));
        // 10:00Z is 18:00 in Manila.
        assertEquals(Greeting.Period.EVENING, Greeting.periodAt(Instant.parse("2026-11-30T10:00:00Z")));
    }

    @Test
    public void carriesTheFirstName() {
        Greeting greeting = Greeting.of(Instant.parse("2026-11-30T01:00:00Z"), AppOrderFixtures.buyer());
        assertEquals(Greeting.Period.MORNING, greeting.getPeriod());
        assertEquals("Maria", greeting.getFirstName());
        assertEquals("", Greeting.of(Instant.parse("2026-11-30T01:00:00Z"), "  ").getFirstName());
    }
}
