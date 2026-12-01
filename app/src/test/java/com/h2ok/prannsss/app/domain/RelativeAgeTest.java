package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;

public class RelativeAgeTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Manila");
    // 12:00 on Dec 1 in Manila.
    private static final Instant NOW = Instant.parse("2026-12-01T04:00:00Z");

    private static RelativeAge ago(long seconds) {
        return RelativeAge.of(NOW.minusSeconds(seconds), NOW, ZONE);
    }

    @Test
    public void underAMinuteIsJustNow() {
        assertEquals(RelativeAge.Unit.JUST_NOW, ago(30).getUnit());
    }

    @Test
    public void aFutureMomentCountsAsJustNow() {
        assertEquals(RelativeAge.Unit.JUST_NOW, ago(-600).getUnit());
    }

    @Test
    public void underAnHourIsMinutes() {
        RelativeAge age = ago(5 * 60 + 20);

        assertEquals(RelativeAge.Unit.MINUTES, age.getUnit());
        assertEquals(5, age.getAmount());
    }

    @Test
    public void laterTheSameDayIsHours() {
        RelativeAge age = ago(2 * 3600 + 120);

        assertEquals(RelativeAge.Unit.HOURS, age.getUnit());
        assertEquals(2, age.getAmount());
    }

    @Test
    public void yesterdayIsByCalendarDay() {
        // 13 hours before 12:00 is 23:00 on Nov 30.
        assertEquals(RelativeAge.Unit.YESTERDAY, ago(13 * 3600).getUnit());
    }

    @Test
    public void justAfterMidnightStillCountsMinutes() {
        Instant now = Instant.parse("2026-11-30T16:10:00Z");
        Instant at = Instant.parse("2026-11-30T15:50:00Z");

        assertEquals(RelativeAge.Unit.MINUTES, RelativeAge.of(at, now, ZONE).getUnit());
    }

    @Test
    public void olderThanYesterdayIsADate() {
        assertEquals(RelativeAge.Unit.DATE, ago(3 * 24 * 3600).getUnit());
    }
}
