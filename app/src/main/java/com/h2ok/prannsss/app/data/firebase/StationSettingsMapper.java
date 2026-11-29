package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.TimeRange;
import com.h2ok.prannsss.app.domain.model.WeeklyHours;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Converts {@link StationSettings} to and from the {@code station/settings} document map. */
public final class StationSettingsMapper {

    private StationSettingsMapper() {
    }

    /**
     * Converts settings to stored fields. Times are "HH:mm", money is Long centavos.
     *
     * @param s the settings
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull StationSettings s) {
        Objects.requireNonNull(s, "settings");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.STATION_NAME, s.getName());
        map.put(FirestorePaths.STATION_PHONE, s.getPhone().e164());
        map.put(FirestorePaths.HOURS, hoursToMap(s.getHours()));
        map.put(FirestorePaths.OPEN_OVERRIDE, s.getOpenOverride().name());
        map.put(FirestorePaths.OVERRIDE_DATE,
                s.getOverrideDate() == null ? null : s.getOverrideDate().toString());
        List<Map<String, Object>> slots = new ArrayList<>();
        for (DeliverySlot slot : s.getSlots()) {
            Map<String, Object> m = new HashMap<>();
            m.put(FirestorePaths.SLOT_START, MapReader.formatTime(slot.getRange().getStart()));
            m.put(FirestorePaths.SLOT_END, MapReader.formatTime(slot.getRange().getEnd()));
            slots.add(m);
        }
        map.put(FirestorePaths.SLOTS, slots);
        map.put(FirestorePaths.DELIVERY_FEE, s.getDeliveryFeeCentavos());
        map.put(FirestorePaths.FETCH_FEE, s.getFetchFeeCentavos());
        map.put(FirestorePaths.DEPOSIT, s.getDepositCentavos());
        map.put(FirestorePaths.DEFAULT_CREDIT_LIMIT, s.getDefaultCreditLimitCentavos());
        map.put(FirestorePaths.REMINDER_TIME, MapReader.formatTime(s.getReminderTime()));
        return map;
    }

    /**
     * Rebuilds settings from stored fields.
     *
     * @param data the document data
     * @return the settings
     * @throws IllegalArgumentException if a field is missing or malformed
     */
    @NonNull
    public static StationSettings fromMap(@NonNull Map<String, Object> data) {
        Objects.requireNonNull(data, "data");
        String overrideText = MapReader.optionalString(data, FirestorePaths.OVERRIDE_DATE);
        StationSettings.OpenOverride override = StationSettings.OpenOverride.valueOf(
                MapReader.string(data, FirestorePaths.OPEN_OVERRIDE, "NONE"));
        List<DeliverySlot> slots = new ArrayList<>();
        Object rawSlots = data.get(FirestorePaths.SLOTS);
        if (rawSlots instanceof List) {
            for (Object item : (List<?>) rawSlots) {
                Map<String, Object> m = MapReader.map(item, "slot");
                slots.add(DeliverySlot.of(MapReader.time(m, FirestorePaths.SLOT_START),
                        MapReader.time(m, FirestorePaths.SLOT_END)));
            }
        }
        return StationSettings.builder()
                .name(MapReader.requireString(data, FirestorePaths.STATION_NAME))
                .phone(PhoneNumber.parse(MapReader.requireString(data, FirestorePaths.STATION_PHONE)))
                .hours(hoursFromMap(MapReader.map(data.get(FirestorePaths.HOURS), "hours")))
                .openOverride(override)
                .overrideDate(overrideText == null ? null : LocalDate.parse(overrideText))
                .slots(slots)
                .deliveryFeeCentavos(MapReader.number(data, FirestorePaths.DELIVERY_FEE))
                .fetchFeeCentavos(MapReader.number(data, FirestorePaths.FETCH_FEE))
                .depositCentavos(MapReader.number(data, FirestorePaths.DEPOSIT))
                .defaultCreditLimitCentavos(
                        MapReader.number(data, FirestorePaths.DEFAULT_CREDIT_LIMIT))
                .reminderTime(MapReader.time(data, FirestorePaths.REMINDER_TIME))
                .build();
    }

    private static Map<String, Object> hoursToMap(WeeklyHours hours) {
        Map<String, Object> out = new HashMap<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            DayHours h = hours.get(day);
            Map<String, Object> m = new HashMap<>();
            m.put(FirestorePaths.DAY_OPEN, h.isOpen());
            if (h.isOpen()) {
                m.put(FirestorePaths.DAY_START, MapReader.formatTime(h.getHours().getStart()));
                m.put(FirestorePaths.DAY_END, MapReader.formatTime(h.getHours().getEnd()));
                TimeRange brk = h.getBreakTime();
                if (brk != null) {
                    m.put(FirestorePaths.DAY_BREAK_START, MapReader.formatTime(brk.getStart()));
                    m.put(FirestorePaths.DAY_BREAK_END, MapReader.formatTime(brk.getEnd()));
                }
            }
            out.put(day.name(), m);
        }
        return out;
    }

    private static WeeklyHours hoursFromMap(Map<String, Object> data) {
        Map<DayOfWeek, DayHours> days = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            Map<String, Object> m = MapReader.map(data.get(day.name()), "hours." + day.name());
            if (!MapReader.bool(m, FirestorePaths.DAY_OPEN, false)) {
                days.put(day, DayHours.closed());
                continue;
            }
            DayHours open = DayHours.of(MapReader.time(m, FirestorePaths.DAY_START),
                    MapReader.time(m, FirestorePaths.DAY_END));
            LocalTime bs = MapReader.optionalTime(m, FirestorePaths.DAY_BREAK_START);
            LocalTime be = MapReader.optionalTime(m, FirestorePaths.DAY_BREAK_END);
            days.put(day, bs != null && be != null ? open.withBreak(bs, be) : open);
        }
        return WeeklyHours.of(days);
    }
}
