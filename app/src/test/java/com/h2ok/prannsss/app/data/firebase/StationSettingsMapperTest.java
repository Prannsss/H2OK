package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.WeeklyHours;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public class StationSettingsMapperTest {

    @Test
    public void defaultsRoundTrip() {
        StationSettings s = StationSettings.defaults();
        assertEquals(s, StationSettingsMapper.fromMap(StationSettingsMapper.toMap(s)));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void wireFormat() {
        Map<String, Object> map = StationSettingsMapper.toMap(StationSettings.defaults());
        assertEquals("+639953952134", map.get("phone"));
        assertEquals(1000L, map.get("deliveryFee"));
        assertEquals(50000L, map.get("defaultCreditLimit"));
        assertEquals("19:00", map.get("reminderTime"));
        assertEquals("NONE", map.get("openOverride"));
        Map<String, Object> hours = (Map<String, Object>) map.get("hours");
        Map<String, Object> monday = (Map<String, Object>) hours.get("MONDAY");
        assertEquals(true, monday.get("open"));
        assertEquals("08:00", monday.get("start"));
        assertEquals("12:00", monday.get("breakStart"));
        assertEquals(false, ((Map<String, Object>) hours.get("SUNDAY")).get("open"));
        List<Map<String, Object>> slots = (List<Map<String, Object>>) map.get("slots");
        assertEquals(4, slots.size());
        assertEquals("08:00", slots.get(0).get("start"));
    }

    @Test
    public void customHoursOverrideAndSlotsRoundTrip() {
        WeeklyHours hours = WeeklyHours.defaults()
                .with(DayOfWeek.SATURDAY, DayHours.of(LocalTime.of(8, 0), LocalTime.of(12, 0)))
                .with(DayOfWeek.WEDNESDAY, DayHours.closed())
                .with(DayOfWeek.FRIDAY, DayHours.of(LocalTime.of(9, 30), LocalTime.of(18, 15))
                        .withBreak(LocalTime.of(12, 30), LocalTime.of(13, 15)));
        StationSettings s = StationSettings.defaults().toBuilder()
                .name("Aqua").hours(hours)
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(LocalDate.of(2026, 12, 25))
                .slots(List.of(DeliverySlot.of(LocalTime.of(9, 0), LocalTime.of(11, 0))))
                .deliveryFeeCentavos(1500).fetchFeeCentavos(2000).depositCentavos(20000)
                .defaultCreditLimitCentavos(100000).reminderTime(LocalTime.of(20, 30))
                .build();
        Map<String, Object> map = StationSettingsMapper.toMap(s);
        assertEquals("2026-12-25", map.get("overrideDate"));
        assertEquals(s, StationSettingsMapper.fromMap(map));
    }

    @Test
    public void noOverrideStoresNullDate() {
        Map<String, Object> map = StationSettingsMapper.toMap(StationSettings.defaults());
        assertTrue(map.containsKey("overrideDate"));
        assertEquals(null, map.get("overrideDate"));
    }

    @Test
    public void emptySlotsRoundTrip() {
        StationSettings s = StationSettings.defaults().toBuilder().slots(List.of()).build();
        assertEquals(s, StationSettingsMapper.fromMap(StationSettingsMapper.toMap(s)));
    }

    @Test
    public void settingsWithoutSlotsFieldGetTheDefaultSlots() {
        Map<String, Object> map = new java.util.HashMap<>(
                StationSettingsMapper.toMap(StationSettings.defaults()));
        map.remove("slots");
        assertEquals(DeliverySlot.defaults(), StationSettingsMapper.fromMap(map).getSlots());
    }

    @Test
    public void slotsListIsStartEndTextPairs() {
        List<Map<String, Object>> list = StationSettingsMapper.slotsToList(
                List.of(DeliverySlot.of(LocalTime.of(8, 0), LocalTime.of(10, 30))));
        assertEquals(1, list.size());
        assertEquals("08:00", list.get(0).get("start"));
        assertEquals("10:30", list.get(0).get("end"));
        assertEquals(2, list.get(0).size());
    }
}
