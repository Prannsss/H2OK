package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.ChangeCalculator;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import org.junit.Test;

import java.time.Instant;

public class OrderHandlingModelTest {

    private static final Instant AT = HandlingFixtures.LATER;

    private static Order pending() {
        return HandlingFixtures.pending(Fulfilment.DELIVERY);
    }

    @Test
    public void advancedWalksTheDeliveryPathAndRecordsHistory() {
        Order accepted = pending().advanced(OrderStatus.ACCEPTED, AT);
        Order preparing = accepted.advanced(OrderStatus.PREPARING, AT.plusSeconds(10));
        Order out = preparing.advanced(OrderStatus.OUT_FOR_DELIVERY, AT.plusSeconds(20));
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, out.getStatus());
        assertEquals(4, out.getStatusHistory().size());
        assertEquals(new StatusChange(OrderStatus.PREPARING, AT.plusSeconds(10)), out.getStatusHistory().get(2));
        assertEquals(OrderStatus.PENDING, pending().getStatus());
    }

    @Test
    public void advancedRefusesSkipsBackwardsAndInputSteps() {
        assertThrows(IllegalStateException.class, () -> pending().advanced(OrderStatus.PREPARING, AT));
        assertThrows(IllegalStateException.class, () -> pending().advanced(OrderStatus.DECLINED, AT));
        assertThrows(IllegalStateException.class, () -> pending().advanced(OrderStatus.COMPLETED, AT));
        Order preparing = HandlingFixtures.at(pending(), OrderStatus.PREPARING);
        assertThrows(IllegalStateException.class, () -> preparing.advanced(OrderStatus.READY_FOR_PICKUP, AT));
        assertThrows(IllegalStateException.class, () -> preparing.advanced(OrderStatus.ACCEPTED, AT));
        Order pickup = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.PICKUP), OrderStatus.PREPARING);
        assertThrows(IllegalStateException.class, () -> pickup.advanced(OrderStatus.OUT_FOR_DELIVERY, AT));
        assertEquals(OrderStatus.READY_FOR_PICKUP, pickup.advanced(OrderStatus.READY_FOR_PICKUP, AT).getStatus());
    }

    @Test
    public void declinedRecordsReasonNoteAndHistory() {
        Order declined = pending().declined(DeclineReason.OUTSIDE_AREA, "  Too far  ", AT);
        assertEquals(OrderStatus.DECLINED, declined.getStatus());
        assertEquals(DeclineReason.OUTSIDE_AREA, declined.getDeclineReason());
        assertEquals("Too far", declined.getDeclineNote());
        assertEquals(new StatusChange(OrderStatus.DECLINED, AT),
                declined.getStatusHistory().get(declined.getStatusHistory().size() - 1));
        assertNull(pending().getDeclineReason());
    }

    @Test
    public void declineWithoutNoteIsFineExceptForOther() {
        assertEquals("", pending().declined(DeclineReason.NO_RIDER, null, AT).getDeclineNote());
        assertThrows(IllegalArgumentException.class, () -> pending().declined(DeclineReason.OTHER, " ", AT));
        assertThrows(IllegalArgumentException.class, () -> pending().declined(DeclineReason.OTHER, null, AT));
        assertTrue(DeclineReason.OTHER.requiresNote());
        assertFalse(DeclineReason.OUT_OF_STOCK.requiresNote());
    }

    @Test
    public void onlyAPendingOrderCanBeDeclined() {
        Order accepted = HandlingFixtures.at(pending(), OrderStatus.ACCEPTED);
        assertThrows(IllegalStateException.class, () -> accepted.declined(DeclineReason.NO_RIDER, null, AT));
        Order cancelled = pending().cancelled(AT);
        assertThrows(IllegalStateException.class, () -> cancelled.declined(DeclineReason.NO_RIDER, null, AT));
    }

    @Test
    public void declineFieldsMustMatchTheStatus() {
        assertThrows(IllegalArgumentException.class, () -> pending().toBuilder()
                .declineReason(DeclineReason.NO_RIDER).declineNote("").build());
        Order declined = pending().declined(DeclineReason.NO_RIDER, null, AT);
        assertThrows(IllegalArgumentException.class, () -> declined.toBuilder().declineNote(null).build());
        assertThrows(IllegalArgumentException.class, () -> declined.toBuilder()
                .declineReason(DeclineReason.OTHER).declineNote("").build());
        // Older declined orders without a reason still load.
        pending().toBuilder().status(OrderStatus.DECLINED).build();
    }

    @Test
    public void riderNoteIsTrimmedLimitedAndClearable() {
        Order accepted = HandlingFixtures.at(pending(), OrderStatus.ACCEPTED);
        Order noted = accepted.withRiderNote("  Kuya Jun, blue motorbike ");
        assertEquals("Kuya Jun, blue motorbike", noted.getRiderNote());
        assertNull(noted.withRiderNote("   ").getRiderNote());
        String max = "x".repeat(Order.MAX_RIDER_NOTE_LENGTH);
        assertEquals(max, accepted.withRiderNote(max).getRiderNote());
        assertThrows(IllegalArgumentException.class, () -> accepted.withRiderNote(max + "x"));
        assertNull(accepted.getRiderNote());
    }

    @Test
    public void riderNoteIsRefusedWhereItMakesNoSense() {
        assertThrows(IllegalStateException.class, () -> pending().withRiderNote("hi"));
        Order pickup = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.PICKUP), OrderStatus.PREPARING);
        assertThrows(IllegalStateException.class, () -> pickup.withRiderNote("hi"));
    }

    @Test
    public void riderNoteSurvivesAdvancing() {
        Order noted = HandlingFixtures.at(pending(), OrderStatus.PREPARING).withRiderNote("Kuya Jun");
        assertEquals("Kuya Jun", noted.advanced(OrderStatus.OUT_FOR_DELIVERY, AT).getRiderNote());
    }

    @Test
    public void completedCashWithChange() {
        Order out = HandlingFixtures.at(pending(), OrderStatus.OUT_FOR_DELIVERY);
        long cash = out.getTotalCentavos() + 1_000L;
        Order done = out.completed(Settlement.cash(cash), AT);
        assertEquals(OrderStatus.COMPLETED, done.getStatus());
        assertEquals(PaymentStatus.PAID, done.getPaymentStatus());
        assertEquals(Long.valueOf(1_000L), done.getChangeCentavos());
        assertEquals(new StatusChange(OrderStatus.COMPLETED, AT),
                done.getStatusHistory().get(done.getStatusHistory().size() - 1));
    }

    @Test
    public void completedRefusesShortCashAndWrongSettlementAndWrongStatus() {
        Order out = HandlingFixtures.at(pending(), OrderStatus.OUT_FOR_DELIVERY);
        assertThrows(ChangeCalculator.InsufficientCashException.class,
                () -> out.completed(Settlement.cash(out.getTotalCentavos() - 1), AT));
        assertThrows(IllegalArgumentException.class, () -> out.completed(Settlement.alreadyPaid(), AT));
        assertThrows(IllegalStateException.class,
                () -> HandlingFixtures.at(pending(), OrderStatus.PREPARING).completed(Settlement.cash(null), AT));
        assertThrows(IllegalStateException.class, () -> pending().completed(Settlement.cash(null), AT));
    }

    @Test
    public void completedUtangIsOnCredit() {
        Order out = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.UTANG, 0),
                OrderStatus.OUT_FOR_DELIVERY);
        Order done = out.completed(Settlement.utang(), AT);
        assertEquals(PaymentStatus.ON_CREDIT, done.getPaymentStatus());
        assertEquals(PaymentMethod.UTANG, done.getPaymentMethod());
    }

    @Test
    public void aCompletedAppOrderCanBeVoided() {
        Order out = HandlingFixtures.at(pending(), OrderStatus.OUT_FOR_DELIVERY);
        Order done = out.completed(Settlement.cash(null), AT);
        Order voided = done.voided(VoidReason.CUSTOMER_RETURNED, null, AT.plusSeconds(60));
        assertEquals(OrderStatus.VOIDED, voided.getStatus());
        assertEquals(VoidReason.CUSTOMER_RETURNED, voided.getVoidReason());
        assertThrows(IllegalStateException.class, () -> out.voided(VoidReason.WRONG_ITEM, null, AT));
    }

    @Test
    public void newFieldsAreInEqualsAndToBuilder() {
        Order a = HandlingFixtures.at(pending(), OrderStatus.ACCEPTED).withRiderNote("a");
        assertEquals(a, a.toBuilder().build());
        assertEquals(a.hashCode(), a.toBuilder().build().hashCode());
        assertFalse(a.equals(a.withRiderNote("b")));
        Order d = pending().declined(DeclineReason.NO_RIDER, null, AT);
        assertFalse(d.equals(d.toBuilder().declineReason(DeclineReason.OUT_OF_STOCK).build()));
    }

    @Test
    public void containerEntryAndNotificationAreValidated() {
        ContainerEntry lend = ContainerEntry.lend("c1", 2, 30_000L, "o1", AT);
        assertEquals(2, lend.getGallonsDelta());
        assertEquals(-2, ContainerEntry.returned("c1", 2, 30_000L, "o1", AT).getGallonsDelta());
        assertThrows(IllegalArgumentException.class, () -> ContainerEntry.lend("c1", 0, 0L, null, AT));
        assertThrows(IllegalArgumentException.class, () -> ContainerEntry.lend("c1", 1, -1L, null, AT));
        assertEquals("o2", lend.withOrderId("o2").getOrderId());
        BuyerNotification n = BuyerNotification.forOrder("Title", "", "o1", AT);
        assertFalse(n.isRead());
        assertTrue(n.asRead().isRead());
        assertEquals("n1", n.withId("n1").getId());
        assertThrows(IllegalArgumentException.class, () -> BuyerNotification.forOrder(" ", "b", "o1", AT));
        assertThrows(IllegalArgumentException.class, () -> Settlement.cash(-1L));
    }
}
