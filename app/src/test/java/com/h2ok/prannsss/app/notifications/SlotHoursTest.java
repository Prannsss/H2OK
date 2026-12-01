package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.h2ok.prannsss.app.domain.order.SlotRules;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public class SlotHoursTest {

    private static Instant at(int hour, int minute) {
        return LocalDate.of(2026, 12, 1).atTime(LocalTime.of(hour, minute)).atZone(SlotRules.STATION_ZONE)
                .toInstant();
    }

    @Test
    public void writesWholeHours() {
        assertEquals("10–12", SlotHours.of(at(10, 0), at(12, 0)));
    }

    @Test
    public void usesTwelveHourClockAndShowsMinutes() {
        assertEquals("1:30–3", SlotHours.of(at(13, 30), at(15, 0)));
        assertEquals("12–2", SlotHours.of(at(12, 0), at(14, 0)));
        assertEquals("12–1", SlotHours.of(at(0, 0), at(1, 0)));
    }

    @Test
    public void noSlotMeansNoHours() {
        assertNull(SlotHours.of(null, at(12, 0)));
        assertNull(SlotHours.of(at(10, 0), null));
    }

    @Test
    public void joinsTheBody() {
        assertEquals("3× Round 5-gal · Delivery 10–12",
                SlotHours.body("3× Round 5-gal", "Delivery", "10–12"));
        assertEquals("3× Round 5-gal · Pickup", SlotHours.body("3× Round 5-gal", "Pickup", null));
        assertEquals("Pickup", SlotHours.body("", "Pickup", null));
    }
}
