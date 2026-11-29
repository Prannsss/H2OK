package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;
import org.junit.Test;

public class WeeklyHoursTest {

    @Test
    public void defaultsAreMondayToFridayWithLunchBreakAndWeekendClosed() {
        WeeklyHours hours = WeeklyHours.defaults();
        for (DayOfWeek day : new DayOfWeek[] {
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}) {
            DayHours d = hours.get(day);
            assertTrue(day.name(), d.isOpen());
            assertEquals(LocalTime.of(8, 0), d.getHours().getStart());
            assertEquals(LocalTime.of(17, 0), d.getHours().getEnd());
            assertEquals(LocalTime.NOON, d.getBreakTime().getStart());
            assertEquals(LocalTime.of(13, 0), d.getBreakTime().getEnd());
        }
        assertFalse(hours.get(DayOfWeek.SATURDAY).isOpen());
        assertFalse(hours.get(DayOfWeek.SUNDAY).isOpen());
    }

    @Test
    public void withReturnsNewInstanceAndKeepsOriginal() {
        WeeklyHours original = WeeklyHours.defaults();
        DayHours saturday = DayHours.of(LocalTime.of(8, 0), LocalTime.of(12, 0));
        WeeklyHours changed = original.with(DayOfWeek.SATURDAY, saturday);

        assertNotSame(original, changed);
        assertEquals(saturday, changed.get(DayOfWeek.SATURDAY));
        assertFalse(original.get(DayOfWeek.SATURDAY).isOpen());
        assertEquals(original.get(DayOfWeek.MONDAY), changed.get(DayOfWeek.MONDAY));
    }

    @Test(expected = IllegalArgumentException.class)
    public void ofRejectsMissingDay() {
        Map<DayOfWeek, DayHours> map = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.FRIDAY) {
                map.put(day, DayHours.closed());
            }
        }
        WeeklyHours.of(map);
    }

    @Test
    public void ofCopiesMapAndIsEqualByValue() {
        Map<DayOfWeek, DayHours> map = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            map.put(day, DayHours.closed());
        }
        WeeklyHours hours = WeeklyHours.of(map);
        map.put(DayOfWeek.MONDAY, DayHours.of(LocalTime.of(8, 0), LocalTime.of(9, 0)));
        assertFalse(hours.get(DayOfWeek.MONDAY).isOpen());
        assertEquals(hours, WeeklyHours.of(map).with(DayOfWeek.MONDAY, DayHours.closed()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void ofRejectsMissingDayWithOtherShape() {
        WeeklyHours.of(new EnumMap<>(DayOfWeek.class));
    }
}
