package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.WeeklyHours;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;

public class HoursDraftTest {

    private static final LocalTime EIGHT = LocalTime.of(8, 0);
    private static final LocalTime FIVE_PM = LocalTime.of(17, 0);

    @Test
    public void roundTripsSavedHours() {
        DayHours saved = DayHours.of(EIGHT, FIVE_PM).withBreak(LocalTime.of(12, 0),
                LocalTime.of(13, 0));

        DayHoursDraft draft = DayHoursDraft.from(DayOfWeek.MONDAY, saved);

        assertNull(draft.validate());
        assertTrue(draft.matches(saved));
        assertEquals(saved, draft.toDayHours());
    }

    @Test
    public void closedDayRemembersDefaultTimes() {
        DayHoursDraft draft = DayHoursDraft.from(DayOfWeek.SUNDAY, DayHours.closed());

        assertFalse(draft.isOpen());
        assertEquals(EIGHT, draft.getTime(HoursField.OPEN));
        assertEquals(FIVE_PM, draft.getTime(HoursField.CLOSE));
        assertTrue(draft.matches(DayHours.closed()));
        assertEquals(DayHours.of(EIGHT, FIVE_PM), draft.withOpen(true).toDayHours());
    }

    @Test
    public void closedDayIgnoresBadTimesWhenComparing() {
        DayHoursDraft draft = DayHoursDraft.from(DayOfWeek.SUNDAY, DayHours.closed())
                .withTime(HoursField.CLOSE, LocalTime.of(6, 0));

        assertNull(draft.validate());
        assertTrue(draft.matches(DayHours.closed()));
    }

    @Test(expected = IllegalStateException.class)
    public void invalidDraftCannotBeConverted() {
        DayHoursDraft.from(DayOfWeek.MONDAY, DayHours.of(EIGHT, FIVE_PM))
                .withTime(HoursField.CLOSE, EIGHT).toDayHours();
    }

    @Test
    public void invalidDraftNeverMatchesSaved() {
        DayHours saved = DayHours.of(EIGHT, FIVE_PM);
        DayHoursDraft draft = DayHoursDraft.from(DayOfWeek.MONDAY, saved)
                .withTime(HoursField.CLOSE, EIGHT);

        assertEquals(DayError.CLOSE_NOT_AFTER_OPEN, draft.validate());
        assertFalse(draft.matches(saved));
    }

    @Test
    public void weeklyDraftTracksChangesAndErrors() {
        WeeklyHours saved = WeeklyHours.defaults();
        WeeklyHoursDraft draft = WeeklyHoursDraft.from(saved);
        assertTrue(draft.matches(saved));
        assertFalse(draft.hasErrors());

        WeeklyHoursDraft changed = draft.with(draft.get(DayOfWeek.FRIDAY).withOpen(false));
        assertFalse(changed.matches(saved));
        assertFalse(changed.toWeeklyHours().get(DayOfWeek.FRIDAY).isOpen());

        WeeklyHoursDraft broken = draft.with(
                draft.get(DayOfWeek.FRIDAY).withTime(HoursField.CLOSE, EIGHT));
        assertTrue(broken.hasErrors());
    }

    @Test
    public void timeFormatUsesTwelveHourClock() {
        assertEquals("8:00 AM", TimeFormats.format(EIGHT));
        assertEquals("5:30 PM", TimeFormats.format(LocalTime.of(17, 30)));
        assertEquals("12:00 PM", TimeFormats.format(LocalTime.NOON));
        assertEquals("12:05 AM", TimeFormats.format(LocalTime.of(0, 5)));
    }
}
