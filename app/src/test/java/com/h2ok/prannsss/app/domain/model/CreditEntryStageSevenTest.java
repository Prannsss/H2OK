package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

/** Stage 7 additions to {@link CreditEntry} and the walk-in rules of {@link Order}. */
public class CreditEntryStageSevenTest {

    private static final Instant T = Instant.parse("2026-12-01T09:30:00Z");

    @Test
    public void paymentIsStoredAsANegativeChangeWithItsMethodAndReference() {
        CreditEntry e = CreditEntry.payment("c1", 10_000L, PaymentMethod.GCASH, "GC-DEMO-ABC123", null, T);
        assertEquals(CreditEntryType.PAYMENT, e.getType());
        assertEquals(-10_000L, e.getAmountCentavos());
        assertEquals(PaymentMethod.GCASH, e.getPaymentMethod());
        assertEquals("GC-DEMO-ABC123", e.getPaymentRef());
        assertEquals("", e.getNote());
    }

    @Test
    public void paymentRefusesZeroAndUtang() {
        assertThrows(IllegalArgumentException.class, () -> CreditEntry.payment("c1", 0L, PaymentMethod.CASH, null, null, T));
        assertThrows(IllegalArgumentException.class,
                () -> CreditEntry.payment("c1", 5L, PaymentMethod.UTANG, null, null, T));
    }

    @Test
    public void ownerAdjustKeepsTheReason() {
        CreditEntry e = CreditEntry.ownerAdjust("c1", -500L, CreditAdjustReason.RETURNED_ITEM, "Cap returned", T);
        assertEquals(CreditEntryType.ADJUST, e.getType());
        assertEquals(CreditAdjustReason.RETURNED_ITEM, e.getAdjustReason());
        assertThrows(IllegalArgumentException.class,
                () -> CreditEntry.ownerAdjust("c1", 0L, CreditAdjustReason.CORRECTION, "x", T));
        assertThrows(IllegalArgumentException.class,
                () -> CreditEntry.ownerAdjust("c1", 5L, CreditAdjustReason.OTHER, " ", T));
    }

    @Test
    public void detailsSurviveWithIdAndWithOrderId() {
        CreditEntry e = CreditEntry.payment("c1", 100L, PaymentMethod.MAYA, "MY-DEMO-ZZZ999", "note", T);
        CreditEntry saved = e.withId("x1").withOrderId("o1");
        assertEquals(PaymentMethod.MAYA, saved.getPaymentMethod());
        assertEquals("MY-DEMO-ZZZ999", saved.getPaymentRef());
        CreditEntry restored = CreditEntry.restore("x1", "c1", CreditEntryType.ADJUST, 50L, null, "n", T, null, null,
                CreditAdjustReason.CORRECTION);
        assertEquals(CreditAdjustReason.CORRECTION, restored.getAdjustReason());
        assertNull(restored.getPaymentMethod());
    }

    @Test
    public void olderEntriesHaveNoStageSevenDetails() {
        CreditEntry charge = CreditEntry.charge("c1", 100L, null, T);
        assertNull(charge.getPaymentMethod());
        assertNull(charge.getPaymentRef());
        assertNull(charge.getAdjustReason());
        assertEquals(charge, CreditEntry.charge("c1", 100L, null, T));
    }

    private static Order.Builder walkIn(long deposit, int gallons) {
        return new Order.Builder().number(OrderNumber.pending("ABC123")).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentMethod(PaymentMethod.CASH)
                .paymentStatus(PaymentStatus.PAID).cash(deposit + 1_000L, 0L)
                .lines(List.of(OrderLine.of(com.h2ok.prannsss.app.domain.LineKind.ADDON, "cap", "Cap", 2, 500L)))
                .subtotalCentavos(1_000L).depositCentavos(deposit).borrowedGallons(gallons)
                .totalCentavos(1_000L + deposit).createdAt(T)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, T)));
    }

    @Test
    public void aWalkInSaleMayLendGallonsToACustomer() {
        Order order = walkIn(15_000L, 1).customer("c1", "Ana").build();
        assertEquals(1, order.getBorrowedGallons());
        assertEquals(16_000L, order.getTotalCentavos());
    }

    @Test
    public void borrowedGallonsOnAWalkInSaleNeedACustomer() {
        assertThrows(IllegalArgumentException.class, () -> walkIn(15_000L, 1).build());
    }

    @Test
    public void aDepositStillNeedsGallons() {
        assertThrows(IllegalArgumentException.class, () -> walkIn(15_000L, 0).customer("c1", "Ana").build());
    }
}
