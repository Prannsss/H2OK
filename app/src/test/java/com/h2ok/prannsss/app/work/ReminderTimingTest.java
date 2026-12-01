package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.schedule.Reminder;

import org.junit.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class ReminderTimingTest {

    private static final Instant FIRE = Instant.parse("2026-11-30T11:00:00Z");

    private static Reminder reminderAt(Instant at) {
        return new Reminder(at, LocalDate.of(2026, 12, 1), "s1", null, Fulfilment.DELIVERY, "10:00–12:00",
                List.of(new Reminder.Item("Round 5-gal", 3)));
    }

    @Test
    public void nothingToRemindMeansNoNextRun() {
        assertTrue(ReminderTiming.nextFireAt(List.of()).isEmpty());
    }

    @Test
    public void theNextRunIsTheBatchMoment() {
        assertEquals(FIRE, ReminderTiming.nextFireAt(List.of(reminderAt(FIRE), reminderAt(FIRE))).orElseThrow());
    }

    @Test
    public void delayIsTheTimeUntilTheMomentAndNeverNegative() {
        assertEquals(Duration.ofHours(2), ReminderTiming.delay(FIRE, FIRE.minus(Duration.ofHours(2))));
        assertEquals(Duration.ZERO, ReminderTiming.delay(FIRE, FIRE.plusSeconds(5)));
    }

    @Test
    public void aRunIsTooLateOnlyAfterTheLimit() {
        assertFalse(ReminderTiming.isTooLate(FIRE, FIRE));
        assertFalse(ReminderTiming.isTooLate(FIRE, FIRE.plus(ReminderTiming.MAX_LATE)));
        assertTrue(ReminderTiming.isTooLate(FIRE, FIRE.plus(ReminderTiming.MAX_LATE).plusSeconds(1)));
    }

    @Test
    public void planningFromJustBeforeKeepsTheMomentUpcoming() {
        assertTrue(ReminderTiming.justBefore(FIRE).isBefore(FIRE));
    }
}
