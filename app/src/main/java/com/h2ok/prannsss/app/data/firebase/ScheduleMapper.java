package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleItems;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Converts {@link Schedule} to and from a {@code schedules/{id}} document.
 *
 * <p>Stored fields: {@code buyerUid}, {@code customerId}, {@code customerName}; {@code items}, a list
 * of {@code {kind, refId, qty}} in the order the order lines will have (refill lines first, then
 * add-ons) so the Security Rules can compare it with a scheduled order line by line; {@code waterTypeId}
 * (absent when there are only add-ons); {@code fulfilment} (lower-case); {@code address}
 * {@code {line, barangay, city, landmark}} (the same shape as an order's address, so the rules can
 * compare the two maps); {@code slot} {@code {start, end}} as {@code "HH:mm"}; {@code daysOfWeek}, a
 * list of ISO day numbers 1 (Monday) to 7 (Sunday), ascending; {@code intervalWeeks} (1 or 2);
 * {@code startDate} and {@code skipDate} as {@code "yyyy-MM-dd"} (skipDate is null when none);
 * {@code paymentMethod} (upper-case); {@code active}; {@code createdAt} and {@code updatedAt}.
 * A refill line's {@code refId} is {@code sizeId_waterTypeId} (see {@link RefillPrice#idFor}).
 */
public final class ScheduleMapper {

    private ScheduleMapper() {
    }

    /**
     * Converts a schedule to its stored fields.
     *
     * @param schedule the schedule
     * @return a mutable map; {@code skipDate} is present and null when there is no skip
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull Schedule schedule) {
        Objects.requireNonNull(schedule, "schedule");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.BUYER_UID, schedule.getBuyerUid());
        map.put(FirestorePaths.CUSTOMER_ID, schedule.getCustomerId());
        map.put(FirestorePaths.CUSTOMER_DISPLAY_NAME, schedule.getCustomerName());
        ScheduleItems items = schedule.getItems();
        map.put(FirestorePaths.SCHEDULE_ITEMS, itemsToList(items));
        if (items.getWaterTypeId() != null) {
            map.put(FirestorePaths.SCHEDULE_WATER_TYPE_ID, items.getWaterTypeId());
        }
        map.put(FirestorePaths.FULFILMENT, FieldCodec.write(schedule.getFulfilment()));
        Address a = schedule.getAddress();
        Map<String, Object> address = new HashMap<>();
        address.put(FirestorePaths.LINE, a.getLine());
        address.put(FirestorePaths.BARANGAY, a.getBarangay());
        address.put(FirestorePaths.CITY, a.getCity());
        address.put(FirestorePaths.LANDMARK, a.getLandmark());
        map.put(FirestorePaths.DELIVERY_ADDRESS, address);
        Map<String, Object> slot = new HashMap<>();
        slot.put(FirestorePaths.SLOT_START, MapReader.formatTime(schedule.getSlot().getRange().getStart()));
        slot.put(FirestorePaths.SLOT_END, MapReader.formatTime(schedule.getSlot().getRange().getEnd()));
        map.put(FirestorePaths.SCHEDULE_SLOT, slot);
        List<Object> days = new ArrayList<>();
        for (DayOfWeek day : new TreeSet<>(schedule.getDaysOfWeek())) {
            days.add((long) day.getValue());
        }
        map.put(FirestorePaths.SCHEDULE_DAYS, days);
        map.put(FirestorePaths.SCHEDULE_INTERVAL_WEEKS, (long) schedule.getIntervalWeeks());
        map.put(FirestorePaths.SCHEDULE_START_DATE, schedule.getStartDate().toString());
        map.put(FirestorePaths.PAYMENT_METHOD, schedule.getPaymentMethod().name());
        map.put(FirestorePaths.ACTIVE, schedule.isActive());
        map.put(FirestorePaths.SCHEDULE_SKIP_DATE,
                schedule.getSkipDate() == null ? null : schedule.getSkipDate().toString());
        map.put(FirestorePaths.CREATED_AT, FieldCodec.timestamp(schedule.getCreatedAt()));
        map.put(FirestorePaths.UPDATED_AT, FieldCodec.timestamp(schedule.getUpdatedAt()));
        return map;
    }

    /**
     * Returns the fields a pause or resume changes.
     *
     * @param active the new state
     * @param at when
     * @return a mutable map with {@code active} and {@code updatedAt}
     */
    @NonNull
    public static Map<String, Object> activeFields(boolean active, @NonNull Instant at) {
        Objects.requireNonNull(at, "at");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.ACTIVE, active);
        map.put(FirestorePaths.UPDATED_AT, FieldCodec.timestamp(at));
        return map;
    }

    /**
     * Returns the fields a "skip next" or its undo changes.
     *
     * @param skipDate the date to leave out, or null to clear it
     * @param at when
     * @return a mutable map with {@code skipDate} (null clears it) and {@code updatedAt}
     */
    @NonNull
    public static Map<String, Object> skipDateFields(@Nullable LocalDate skipDate, @NonNull Instant at) {
        Objects.requireNonNull(at, "at");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.SCHEDULE_SKIP_DATE, skipDate == null ? null : skipDate.toString());
        map.put(FirestorePaths.UPDATED_AT, FieldCodec.timestamp(at));
        return map;
    }

    /**
     * Rebuilds a schedule.
     *
     * @param id the document id
     * @param data the document data
     * @return the schedule
     * @throws IllegalArgumentException if a field is missing or invalid, or the data breaks a
     *         schedule rule
     */
    @NonNull
    public static Schedule fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        Map<String, Object> slot = MapReader.map(data.get(FirestorePaths.SCHEDULE_SLOT),
                FirestorePaths.SCHEDULE_SLOT);
        Map<String, Object> address = MapReader.map(data.get(FirestorePaths.DELIVERY_ADDRESS),
                FirestorePaths.DELIVERY_ADDRESS);
        return Schedule.builder()
                .id(id)
                .buyerUid(MapReader.requireString(data, FirestorePaths.BUYER_UID))
                .customer(MapReader.requireString(data, FirestorePaths.CUSTOMER_ID),
                        MapReader.string(data, FirestorePaths.CUSTOMER_DISPLAY_NAME, ""))
                .items(itemsFromList(data.get(FirestorePaths.SCHEDULE_ITEMS),
                        MapReader.optionalString(data, FirestorePaths.SCHEDULE_WATER_TYPE_ID)))
                .fulfilment(FieldCodec.enumValue(data, FirestorePaths.FULFILMENT, Fulfilment.class))
                .address(Address.builder()
                        .line(MapReader.string(address, FirestorePaths.LINE, ""))
                        .barangay(MapReader.string(address, FirestorePaths.BARANGAY, ""))
                        .city(MapReader.string(address, FirestorePaths.CITY, ""))
                        .landmark(MapReader.string(address, FirestorePaths.LANDMARK, ""))
                        .build())
                .slot(DeliverySlot.of(MapReader.time(slot, FirestorePaths.SLOT_START),
                        MapReader.time(slot, FirestorePaths.SLOT_END)))
                .daysOfWeek(daysFromList(data.get(FirestorePaths.SCHEDULE_DAYS)))
                .intervalWeeks((int) MapReader.number(data, FirestorePaths.SCHEDULE_INTERVAL_WEEKS))
                .startDate(date(MapReader.requireString(data, FirestorePaths.SCHEDULE_START_DATE)))
                .paymentMethod(paymentMethod(MapReader.requireString(data, FirestorePaths.PAYMENT_METHOD)))
                .active(MapReader.bool(data, FirestorePaths.ACTIVE, true))
                .skipDate(optionalDate(MapReader.optionalString(data, FirestorePaths.SCHEDULE_SKIP_DATE)))
                .createdAt(FieldCodec.instant(data, FirestorePaths.CREATED_AT))
                .updatedAt(FieldCodec.instant(data, FirestorePaths.UPDATED_AT))
                .build();
    }

    private static List<Object> itemsToList(ScheduleItems items) {
        List<Object> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : items.getSizeQuantities().entrySet()) {
            list.add(itemToMap(LineKind.REFILL, RefillPrice.idFor(e.getKey(), items.getWaterTypeId()),
                    e.getValue()));
        }
        for (Map.Entry<String, Integer> e : items.getAddonQuantities().entrySet()) {
            list.add(itemToMap(LineKind.ADDON, e.getKey(), e.getValue()));
        }
        return list;
    }

    private static Map<String, Object> itemToMap(LineKind kind, String refId, int qty) {
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.LINE_KIND, FieldCodec.write(kind));
        map.put(FirestorePaths.LINE_REF_ID, refId);
        map.put(FirestorePaths.LINE_QTY, (long) qty);
        return map;
    }

    private static ScheduleItems itemsFromList(Object value, @Nullable String waterTypeId) {
        if (!(value instanceof List)) {
            throw new IllegalArgumentException("Missing or invalid list: " + FirestorePaths.SCHEDULE_ITEMS);
        }
        Map<String, Integer> sizes = new LinkedHashMap<>();
        Map<String, Integer> addons = new LinkedHashMap<>();
        for (Object item : (List<?>) value) {
            Map<String, Object> m = MapReader.map(item, FirestorePaths.SCHEDULE_ITEMS);
            LineKind kind = FieldCodec.enumValue(m, FirestorePaths.LINE_KIND, LineKind.class);
            String refId = MapReader.requireString(m, FirestorePaths.LINE_REF_ID);
            int qty = (int) MapReader.number(m, FirestorePaths.LINE_QTY);
            if (kind == LineKind.REFILL) {
                sizes.put(sizeIdOf(refId, waterTypeId), qty);
            } else {
                addons.put(refId, qty);
            }
        }
        return ScheduleItems.of(sizes, waterTypeId, addons);
    }

    /** The size id is the price id without its {@code _waterTypeId} ending. */
    private static String sizeIdOf(String refId, @Nullable String waterTypeId) {
        if (waterTypeId == null) {
            throw new IllegalArgumentException("A refill item needs a water type: " + refId);
        }
        String suffix = "_" + waterTypeId;
        if (!refId.endsWith(suffix) || refId.length() == suffix.length()) {
            throw new IllegalArgumentException("A refill item does not match the water type: " + refId);
        }
        return refId.substring(0, refId.length() - suffix.length());
    }

    private static Set<DayOfWeek> daysFromList(Object value) {
        if (!(value instanceof List)) {
            throw new IllegalArgumentException("Missing or invalid list: " + FirestorePaths.SCHEDULE_DAYS);
        }
        Set<DayOfWeek> days = new TreeSet<>();
        for (Object item : (List<?>) value) {
            if (!(item instanceof Number)) {
                throw new IllegalArgumentException("Invalid day of week: " + item);
            }
            try {
                days.add(DayOfWeek.of(((Number) item).intValue()));
            } catch (DateTimeException e) {
                throw new IllegalArgumentException("Invalid day of week: " + item, e);
            }
        }
        return days;
    }

    private static PaymentMethod paymentMethod(String text) {
        try {
            return PaymentMethod.valueOf(text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown PaymentMethod: " + text, e);
        }
    }

    private static LocalDate date(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date: " + text, e);
        }
    }

    @Nullable
    private static LocalDate optionalDate(@Nullable String text) {
        return text == null ? null : date(text);
    }
}
