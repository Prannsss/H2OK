package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.domain.schedule.ScheduleItems;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The {@code schedules/{id}} document: field names, the items list the rules compare, round trips. */
public class ScheduleMapperTest {

    private static Schedule monThu() {
        return ScheduleFixtures.builder("sch1", Set.of(DayOfWeek.THURSDAY, DayOfWeek.MONDAY)).build();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @Test
    public void storesEveryFieldWithItsStoredType() {
        Map<String, Object> map = ScheduleMapper.toMap(monThu());

        assertEquals("buyer1", map.get("buyerUid"));
        assertEquals("buyer1", map.get("customerId"));
        assertEquals("Maria Santos", map.get("customerName"));
        assertEquals("delivery", map.get("fulfilment"));
        assertEquals("CASH", map.get("paymentMethod"));
        assertEquals(1L, map.get("intervalWeeks"));
        assertEquals("2026-11-01", map.get("startDate"));
        assertEquals(true, map.get("active"));
        assertTrue(map.containsKey("skipDate"));
        assertNull(map.get("skipDate"));
        assertEquals(new Timestamp(ScheduleFixtures.CREATED.getEpochSecond(), 0), map.get("createdAt"));
        assertEquals(new Timestamp(ScheduleFixtures.CREATED.getEpochSecond(), 0), map.get("updatedAt"));
        assertEquals("purified", map.get("waterTypeId"));
        Map<String, Object> slot = map(map.get("slot"));
        assertEquals("10:00", slot.get("start"));
        assertEquals("12:00", slot.get("end"));
    }

    @Test
    public void daysAreIsoNumbersInAscendingOrder() {
        assertEquals(List.of(1L, 4L), ScheduleMapper.toMap(monThu()).get("daysOfWeek"));
    }

    @Test
    public void itemsListRefillsFirstThenAddOnsWithThePriceIdAsRefId() {
        Map<String, Integer> sizes = new LinkedHashMap<>();
        sizes.put(SeedCatalog.ROUND5, 3);
        sizes.put("slim5", 2);
        Map<String, Integer> addons = new LinkedHashMap<>();
        addons.put("cap", 4);
        Schedule schedule = monThu().toBuilder()
                .items(ScheduleItems.of(sizes, SeedCatalog.PURIFIED, addons)).build();

        List<?> items = (List<?>) ScheduleMapper.toMap(schedule).get("items");

        assertEquals(3, items.size());
        assertEquals("refill", map(items.get(0)).get("kind"));
        assertEquals("round5_purified", map(items.get(0)).get("refId"));
        assertEquals(3L, map(items.get(0)).get("qty"));
        assertEquals("slim5_purified", map(items.get(1)).get("refId"));
        assertEquals("addon", map(items.get(2)).get("kind"));
        assertEquals("cap", map(items.get(2)).get("refId"));
        assertEquals(4L, map(items.get(2)).get("qty"));
    }

    @Test
    public void addressUsesTheSameFourKeysAsAnOrderAddress() {
        Map<String, Object> address = map(ScheduleMapper.toMap(monThu()).get("address"));
        assertEquals(Set.of("line", "barangay", "city", "landmark"), address.keySet());
    }

    @Test
    public void roundTripsASchedule() {
        Schedule original = monThu().toBuilder().intervalWeeks(2).paymentMethod(PaymentMethod.GCASH)
                .fulfilment(Fulfilment.FETCH_REFILL).skipDate(LocalDate.of(2026, 12, 7)).active(false)
                .updatedAt(Instant.parse("2026-11-25T01:00:00Z")).build();

        Schedule back = ScheduleMapper.fromMap("sch1", ScheduleMapper.toMap(original));

        assertEquals(original, back);
        assertFalse(back.isActive());
        assertEquals(LocalDate.of(2026, 12, 7), back.getSkipDate());
        assertEquals(Fulfilment.FETCH_REFILL, back.getFulfilment());
    }

    @Test
    public void roundTripsItemsWithSizesWaterTypeAndAddOns() {
        Map<String, Integer> sizes = new LinkedHashMap<>();
        sizes.put(SeedCatalog.ROUND5, 3);
        sizes.put("slim5", 2);
        Map<String, Integer> addons = new LinkedHashMap<>();
        addons.put("cap", 4);
        ScheduleItems items = ScheduleItems.of(sizes, SeedCatalog.MINERAL, addons);
        Schedule original = monThu().toBuilder().items(items).build();

        ScheduleItems back = ScheduleMapper.fromMap("sch1", ScheduleMapper.toMap(original)).getItems();

        assertEquals(items, back);
        assertEquals(List.of(SeedCatalog.ROUND5, "slim5"), List.copyOf(back.getSizeQuantities().keySet()));
        assertEquals(SeedCatalog.MINERAL, back.getWaterTypeId());
    }

    @Test
    public void addOnOnlySchedulesHaveNoWaterType() {
        ScheduleItems items = ScheduleItems.of(Map.of(), null, Map.of("cap", 2));
        Map<String, Object> map = ScheduleMapper.toMap(monThu().toBuilder().items(items).build());

        assertFalse(map.containsKey("waterTypeId"));
        assertEquals(items, ScheduleMapper.fromMap("sch1", map).getItems());
    }

    @Test
    public void everyOtherWeekAndEveryDayRoundTrip() {
        Schedule all = ScheduleFixtures.builder("sch2", Set.of(DayOfWeek.values())).intervalWeeks(2).build();
        assertEquals(all, ScheduleMapper.fromMap("sch2", ScheduleMapper.toMap(all)));
    }

    @Test
    public void aMissingActiveFlagReadsAsActive() {
        Map<String, Object> map = ScheduleMapper.toMap(monThu());
        map.remove("active");
        assertTrue(ScheduleMapper.fromMap("sch1", map).isActive());
    }

    @Test
    public void aDocumentWithoutRequiredFieldsIsRejected() {
        for (String key : List.of("buyerUid", "customerId", "items", "fulfilment", "address", "slot",
                "daysOfWeek", "intervalWeeks", "startDate", "paymentMethod", "createdAt", "updatedAt")) {
            Map<String, Object> map = ScheduleMapper.toMap(monThu());
            map.remove(key);
            assertThrows(key, IllegalArgumentException.class, () -> ScheduleMapper.fromMap("sch1", map));
        }
    }

    @Test
    public void invalidValuesAreRejectedWithAClearError() {
        assertRejected("daysOfWeek", List.of(8L));
        assertRejected("daysOfWeek", List.of());
        assertRejected("intervalWeeks", 3L);
        assertRejected("startDate", "2026-13-40");
        assertRejected("paymentMethod", "BARTER");
        assertRejected("fulfilment", "pickup");
        assertRejected("skipDate", "tomorrow");
        assertRejected("items", List.of());
    }

    @Test
    public void aRefillItemThatDoesNotEndWithTheWaterTypeIsRejected() {
        Map<String, Object> map = ScheduleMapper.toMap(monThu());
        map.put("waterTypeId", "alkaline");
        assertThrows(IllegalArgumentException.class, () -> ScheduleMapper.fromMap("sch1", map));
    }

    @Test
    public void pauseFieldsChangeOnlyActiveAndUpdatedAt() {
        Instant at = Instant.parse("2026-11-26T02:00:00Z");
        Map<String, Object> fields = ScheduleMapper.activeFields(false, at);

        assertEquals(Set.of("active", "updatedAt"), fields.keySet());
        assertEquals(false, fields.get("active"));
        assertEquals(new Timestamp(at.getEpochSecond(), 0), fields.get("updatedAt"));
    }

    @Test
    public void skipFieldsSetOrClearTheDate() {
        Instant at = Instant.parse("2026-11-26T02:00:00Z");

        Map<String, Object> set = ScheduleMapper.skipDateFields(LocalDate.of(2026, 12, 3), at);
        assertEquals("2026-12-03", set.get("skipDate"));
        assertEquals(Set.of("skipDate", "updatedAt"), set.keySet());

        Map<String, Object> cleared = ScheduleMapper.skipDateFields(null, at);
        assertTrue(cleared.containsKey("skipDate"));
        assertNull(cleared.get("skipDate"));
    }

    private static void assertRejected(String key, Object badValue) {
        Map<String, Object> map = new HashMap<>(ScheduleMapper.toMap(monThu()));
        map.put(key, badValue);
        assertThrows(key, IllegalArgumentException.class, () -> ScheduleMapper.fromMap("sch1", map));
    }
}
