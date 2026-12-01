package com.h2ok.prannsss.app.domain.order;

import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.NOW;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.TODAY;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.address;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.buyer;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.customer;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.deliveryDraft;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.placementBuilder;
import static com.h2ok.prannsss.app.domain.order.AppOrderFixtures.settings;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;

import org.junit.Test;

public class OrderPlacementBuilderTest {

    private final OrderPlacementBuilder builder = placementBuilder();

    private Order build(OrderDraft draft) {
        return builder.build(draft, SeedCatalog.catalog(), settings(), customer(false, 0L, 0L), buyer());
    }

    private OrderDraftException.Reason reasonOf(OrderDraft draft) {
        return assertThrows(OrderDraftException.class, () -> build(draft)).getReason();
    }

    @Test
    public void threeGallonDeliveryIsAPendingAppOrderOfPesos120() {
        Order order = build(deliveryDraft());
        assertEquals(Channel.APP, order.getChannel());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(Fulfilment.DELIVERY, order.getFulfilment());
        assertEquals(9_000L, order.getSubtotalCentavos());
        assertEquals(3_000L, order.getDeliveryFeeCentavos());
        assertEquals(12_000L, order.getTotalCentavos());
        assertEquals("buyer1", order.getBuyerUid());
        assertEquals("buyer1", order.getCustomerId());
        assertEquals("Maria Santos", order.getCustomerName());
        assertEquals(PaymentMethod.CASH, order.getPaymentMethod());
        assertEquals(PaymentStatus.UNPAID, order.getPaymentStatus());
        assertEquals(Order.NEW_ID, order.getId());
        assertTrue(order.isNumberPending());
        assertEquals(NOW, order.getCreatedAt());
        assertEquals(1, order.getStatusHistory().size());
        assertEquals(OrderStatus.PENDING, order.getStatusHistory().get(0).getStatus());
    }

    @Test
    public void linesAreSnapshotsAtTodaysPrices() {
        Order order = build(deliveryDraft());
        assertEquals(1, order.getLines().size());
        assertEquals(3, order.getLines().get(0).getQty());
        assertEquals(3_000L, order.getLines().get(0).getUnitPriceCentavos());
        assertEquals("Round 5-gal · Purified", order.getLines().get(0).getName());
    }

    @Test
    public void addressAndSlotAreSnapshotted() {
        Order order = build(deliveryDraft());
        assertEquals("12 Rizal St", order.getDeliveryAddress().getLine());
        assertEquals("Blue gate", order.getDeliveryAddress().getLandmark());
        assertNull(order.getDeliveryAddress().getId());
        assertEquals(AppOrderFixtures.todayMorning().getStart(), order.getSlotStart());
        assertEquals(AppOrderFixtures.todayMorning().getEnd(), order.getSlotEnd());
    }

    @Test
    public void borrowedGallonsAddTheDeposit() {
        Order order = build(deliveryDraft().withBorrowedGallons(2));
        assertEquals(2, order.getBorrowedGallons());
        assertEquals(30_000L, order.getDepositCentavos());
        assertEquals(42_000L, order.getTotalCentavos());
    }

    @Test
    public void fetchAndRefillCarriesTheFetchFee() {
        Order order = build(deliveryDraft().withFulfilment(Fulfilment.FETCH_REFILL));
        assertEquals(3_000L, order.getFetchFeeCentavos());
        assertEquals(0L, order.getDeliveryFeeCentavos());
    }

    @Test
    public void pickupNeedsNoAddressOrSlotAndDropsTheAddress() {
        OrderDraft pickup = OrderDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 1)
                .withWaterType(SeedCatalog.PURIFIED);
        Order order = build(pickup);
        assertEquals(Fulfilment.PICKUP, order.getFulfilment());
        assertNull(order.getSlotStart());
        assertNull(order.getDeliveryAddress());
        assertEquals(3_000L, order.getTotalCentavos());

        Order withLeftovers = build(deliveryDraft().withFulfilment(Fulfilment.PICKUP));
        assertNull(withLeftovers.getDeliveryAddress());
        assertNotNull(withLeftovers.getSlotStart());
        assertEquals(0L, withLeftovers.getDeliveryFeeCentavos());
    }

    @Test
    public void emptyDraftIsRefused() {
        assertEquals(OrderDraftException.Reason.EMPTY, reasonOf(OrderDraft.empty()));
    }

    @Test
    public void aProductThatIsNotOfferedIsRefused() {
        OrderDraft draft = deliveryDraft().withSizeQuantity(SeedCatalog.JUG4, 1)
                .withWaterType(SeedCatalog.MINERAL);
        assertThrows(NotOfferedException.class, () -> build(draft));
    }

    @Test
    public void moreThanSixLinesIsRefused() {
        OrderDraft draft = deliveryDraft();
        for (int i = 0; i < 7; i++) {
            draft = draft.withAddonQuantity("addon" + i, 1);
        }
        assertEquals(OrderDraftException.Reason.TOO_MANY_LINES, reasonOf(draft));
    }

    @Test
    public void deliveryWithoutAnAddressIsRefused() {
        assertEquals(OrderDraftException.Reason.MISSING_ADDRESS, reasonOf(deliveryDraft().withAddress(null)));
        assertEquals(OrderDraftException.Reason.MISSING_ADDRESS, reasonOf(
                deliveryDraft().withFulfilment(Fulfilment.FETCH_REFILL).withAddress(null)));
    }

    @Test
    public void deliveryWithoutASlotIsRefused() {
        assertEquals(OrderDraftException.Reason.MISSING_SLOT, reasonOf(deliveryDraft().withSlot(null)));
    }

    @Test
    public void aSlotInThePastIsRefused() {
        assertEquals(OrderDraftException.Reason.SLOT_UNAVAILABLE, reasonOf(deliveryDraft()
                .withSlot(SlotOption.of(TODAY, com.h2ok.prannsss.app.domain.model.DeliverySlot.defaults().get(0)))));
        assertEquals(OrderDraftException.Reason.SLOT_UNAVAILABLE, reasonOf(deliveryDraft()
                .withSlot(SlotOption.of(TODAY.minusDays(1), AppOrderFixtures.MORNING))));
    }

    @Test
    public void aSlotOutsideTheStationSlotsOrHoursIsRefused() {
        OrderDraft draft = deliveryDraft().withSlot(SlotOption.of(TODAY.plusDays(1),
                com.h2ok.prannsss.app.domain.model.DeliverySlot.of(java.time.LocalTime.of(18, 0),
                        java.time.LocalTime.of(20, 0))));
        assertEquals(OrderDraftException.Reason.SLOT_UNAVAILABLE, reasonOf(draft));
    }

    @Test
    public void aSlotMoreThanSixDaysAheadIsRefused() {
        assertEquals(OrderDraftException.Reason.SLOT_UNAVAILABLE, reasonOf(deliveryDraft()
                .withSlot(SlotOption.of(TODAY.plusDays(7), AppOrderFixtures.MORNING))));
    }

    @Test
    public void aSameDaySlotWhileTheStationIsClosedIsRefused() {
        OrderPlacementBuilder closedNow = new OrderPlacementBuilder(
                new OrderDraftPricer(new com.h2ok.prannsss.app.domain.PriceCalculator()),
                java.time.Clock.fixed(Instant6amMonday(), java.time.ZoneOffset.UTC), new java.util.Random(1));
        OrderDraftException e = assertThrows(OrderDraftException.class, () -> closedNow.build(deliveryDraft(),
                SeedCatalog.catalog(), settings(), customer(false, 0L, 0L), buyer()));
        assertEquals(OrderDraftException.Reason.SLOT_UNAVAILABLE, e.getReason());
    }

    private static java.time.Instant Instant6amMonday() {
        return java.time.Instant.parse("2026-11-29T22:00:00Z");
    }

    @Test
    public void demoGcashIsProcessingWithAReference() {
        Order order = build(deliveryDraft().withPaymentMethod(PaymentMethod.GCASH));
        assertEquals(PaymentStatus.PROCESSING, order.getPaymentStatus());
        assertTrue(order.getPaymentRef().startsWith("GC-DEMO-"));
        assertEquals(OrderStatus.PENDING, order.getStatus());
        Order maya = build(deliveryDraft().withPaymentMethod(PaymentMethod.MAYA));
        assertTrue(maya.getPaymentRef().startsWith("MY-DEMO-"));
    }

    @Test
    public void cashHasNoReference() {
        assertNull(build(deliveryDraft()).getPaymentRef());
    }

    @Test
    public void utangIsRefusedWhenCreditIsOff() {
        OrderDraft draft = deliveryDraft().withPaymentMethod(PaymentMethod.UTANG);
        CreditRefusedException e = assertThrows(CreditRefusedException.class, () -> builder.build(draft,
                SeedCatalog.catalog(), settings(), customer(false, 50_000L, 0L), buyer()));
        assertEquals(CreditCheck.Outcome.CREDIT_OFF, e.getCheck().getOutcome());
    }

    @Test
    public void utangIsRefusedWhenOverTheLimit() {
        OrderDraft draft = deliveryDraft().withPaymentMethod(PaymentMethod.UTANG);
        CreditRefusedException e = assertThrows(CreditRefusedException.class, () -> builder.build(draft,
                SeedCatalog.catalog(), settings(), customer(true, 50_000L, 40_000L), buyer()));
        assertEquals(CreditCheck.Outcome.OVER_LIMIT, e.getCheck().getOutcome());
    }

    @Test
    public void utangWithinTheLimitIsUnpaidUntilTheOwnerCompletesIt() {
        OrderDraft draft = deliveryDraft().withPaymentMethod(PaymentMethod.UTANG);
        Order order = builder.build(draft, SeedCatalog.catalog(), settings(), customer(true, 50_000L, 38_000L),
                buyer());
        assertEquals(PaymentMethod.UTANG, order.getPaymentMethod());
        assertEquals(PaymentStatus.UNPAID, order.getPaymentStatus());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertFalse(order.isDemoPayment());
        // exactly at the limit is allowed
        assertNotNull(builder.build(draft, SeedCatalog.catalog(), settings(), customer(true, 50_000L, 38_000L),
                buyer()));
    }

    @Test
    public void aCustomerThatIsNotTheBuyerIsRefused() {
        com.h2ok.prannsss.app.domain.model.Customer other = com.h2ok.prannsss.app.domain.model.Customer.of(
                "someoneElse", "Ana", null, false, 0L, 0L, 0L, 0, NOW);
        OrderDraftException e = assertThrows(OrderDraftException.class, () -> builder.build(deliveryDraft(),
                SeedCatalog.catalog(), settings(), other, buyer()));
        assertEquals(OrderDraftException.Reason.CUSTOMER_MISMATCH, e.getReason());
        assertEquals("12 Rizal St", address().getLine());
    }
}
