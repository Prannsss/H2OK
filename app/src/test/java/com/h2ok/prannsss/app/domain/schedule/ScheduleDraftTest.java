package com.h2ok.prannsss.app.domain.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ScheduleDraftTest {

    private final Catalog catalog = SeedCatalog.catalog();
    private final StationSettings settings = AppOrderFixtures.settings();
    private final LocalDate today = ScheduleFixtures.TODAY;

    private ScheduleDraft valid() {
        return ScheduleDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 3).withWaterType(SeedCatalog.PURIFIED)
                .withAddress(AppOrderFixtures.address()).withSlot(AppOrderFixtures.MORNING)
                .withDay(DayOfWeek.MONDAY, true).withDay(DayOfWeek.THURSDAY, true).withStartDate(today.plusDays(1));
    }

    private List<ScheduleDraftError> errors(ScheduleDraft draft) {
        return draft.validate(catalog, settings, today);
    }

    @Test
    public void aCompleteDraftHasNoErrorsAndBuildsASchedule() {
        assertTrue(errors(valid()).isEmpty());
        Schedule s = valid().toSchedule("buyer1", "buyer1", "Maria", ScheduleFixtures.NOW, catalog, settings, today);
        assertEquals(Schedule.NEW_ID, s.getId());
        assertTrue(s.isActive());
        assertEquals(Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), s.getDaysOfWeek());
        assertEquals(1, s.getIntervalWeeks());
        assertEquals(PaymentMethod.CASH, s.getPaymentMethod());
        assertEquals(ScheduleFixtures.NOW, s.getCreatedAt());
    }

    @Test
    public void anEmptyDraftListsEverythingInScreenOrder() {
        assertEquals(List.of(ScheduleDraftError.NO_ITEMS, ScheduleDraftError.MISSING_ADDRESS,
                ScheduleDraftError.MISSING_SLOT, ScheduleDraftError.NO_DAYS, ScheduleDraftError.MISSING_START_DATE),
                errors(ScheduleDraft.empty()));
    }

    @Test
    public void containersNeedAWaterType() {
        assertEquals(List.of(ScheduleDraftError.MISSING_WATER_TYPE), errors(valid().withWaterType(null)));
    }

    @Test
    public void anItemThatIsNotOfferedIsAnError() {
        ScheduleDraft draft = valid().withSizeQuantity(SeedCatalog.JUG4, 1).withWaterType(SeedCatalog.MINERAL);
        assertEquals(List.of(ScheduleDraftError.ITEM_NOT_OFFERED), errors(draft));
    }

    @Test
    public void tooManyProductsIsAnError() {
        ScheduleDraft draft = ScheduleDraft.empty();
        Map<String, Integer> many = new LinkedHashMap<>();
        for (int i = 0; i <= Cart.MAX_LINES; i++) {
            draft = draft.withAddonQuantity("addon" + i, 1);
            many.put("addon" + i, 1);
        }
        assertTrue(errors(draft).contains(ScheduleDraftError.TOO_MANY_LINES));
        assertThrows(IllegalArgumentException.class, () -> ScheduleItems.of(Map.of(), null, many));
    }

    @Test
    public void pickupIsNotAllowed() {
        assertEquals(List.of(ScheduleDraftError.PICKUP_NOT_ALLOWED),
                errors(valid().withFulfilment(Fulfilment.PICKUP)));
        assertTrue(errors(valid().withFulfilment(Fulfilment.FETCH_REFILL)).isEmpty());
    }

    @Test
    public void theWindowMustBeAStationSlot() {
        DeliverySlot odd = DeliverySlot.of(LocalTime.of(9, 0), LocalTime.of(11, 0));
        assertEquals(List.of(ScheduleDraftError.SLOT_NOT_OFFERED), errors(valid().withSlot(odd)));
    }

    @Test
    public void aNewScheduleCannotStartInThePast() {
        assertEquals(List.of(ScheduleDraftError.START_IN_PAST), errors(valid().withStartDate(today.minusDays(1))));
        assertTrue(errors(valid().withStartDate(today)).isEmpty());
    }

    @Test
    public void invalidDraftsThrowWithTheErrors() {
        ScheduleDraftException e = assertThrows(ScheduleDraftException.class,
                () -> ScheduleDraft.empty().toSchedule("b", "b", "B", ScheduleFixtures.NOW, catalog, settings, today));
        assertTrue(e.getErrors().contains(ScheduleDraftError.NO_ITEMS));
    }

    @Test
    public void intervalMustBeOneOrTwo() {
        assertEquals(2, valid().withIntervalWeeks(2).getIntervalWeeks());
        assertThrows(IllegalArgumentException.class, () -> valid().withIntervalWeeks(3));
        assertThrows(IllegalArgumentException.class, () -> valid().withIntervalWeeks(0));
    }

    @Test
    public void removingTheLastDayIsAnError() {
        ScheduleDraft draft = valid().withDay(DayOfWeek.MONDAY, false).withDay(DayOfWeek.THURSDAY, false);
        assertEquals(List.of(ScheduleDraftError.NO_DAYS), errors(draft));
    }

    @Test
    public void editingKeepsIdSwitchSkipAndCreationTime() {
        Schedule saved = ScheduleFixtures.builder("s9", Set.of(DayOfWeek.TUESDAY)).active(false)
                .skipDate(LocalDate.of(2026, 12, 8)).build();
        Instant later = ScheduleFixtures.NOW;
        ScheduleDraft draft = ScheduleDraft.fromSchedule(saved).withSizeQuantity(SeedCatalog.ROUND5, 5);
        assertTrue(draft.isEditing());
        Schedule edited = draft.toSchedule("ignored", "ignored", "ignored", later, catalog, settings, today);
        assertEquals("s9", edited.getId());
        assertFalse(edited.isActive());
        assertEquals(LocalDate.of(2026, 12, 8), edited.getSkipDate());
        assertEquals(ScheduleFixtures.CREATED, edited.getCreatedAt());
        assertEquals(later, edited.getUpdatedAt());
        assertEquals(Integer.valueOf(5), edited.getItems().getSizeQuantities().get(SeedCatalog.ROUND5));
        assertEquals(saved.getBuyerUid(), edited.getBuyerUid());
        // A start date that was valid when saved stays valid while editing.
        assertTrue(draft.validate(catalog, settings, today).isEmpty());
    }

    @Test
    public void scheduleRejectsInvalidShapes() {
        assertThrows(IllegalArgumentException.class,
                () -> ScheduleFixtures.builder("s", Set.of()).build());
        assertThrows(IllegalArgumentException.class,
                () -> ScheduleFixtures.builder("s", Set.of(DayOfWeek.MONDAY)).fulfilment(Fulfilment.PICKUP).build());
        assertThrows(IllegalArgumentException.class,
                () -> ScheduleFixtures.builder("s", Set.of(DayOfWeek.MONDAY)).intervalWeeks(3).build());
    }

    @Test
    public void pauseResumeAndSkipNext() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
        assertFalse(s.withActive(false, ScheduleFixtures.NOW).isActive());
        Schedule skipped = s.skippingNext(ScheduleFixtures.NOW, Set.of()).orElseThrow();
        assertEquals(LocalDate.of(2026, 11, 30), skipped.getSkipDate());
        Schedule again = skipped.skippingNext(ScheduleFixtures.NOW, Set.of()).orElseThrow();
        assertEquals(skipped.getSkipDate(), again.getSkipDate());
        assertEquals(LocalDate.of(2026, 12, 1),
                s.skippingNext(ScheduleFixtures.NOW, Set.of(LocalDate.of(2026, 11, 30))).orElseThrow().getSkipDate());
    }

    @Test
    public void draftBuildsAnOrderDraftForPricing() {
        assertEquals(PaymentMethod.CASH, valid().toOrderDraft(today).getPaymentMethod());
        assertEquals(0, valid().toOrderDraft(today).getBorrowedGallons());
        assertEquals(3, valid().toOrderDraft(today).getSizeQuantity(SeedCatalog.ROUND5));
    }
}
