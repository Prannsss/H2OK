package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class AppOrderModelTest {

    private static final Instant LATER = Instant.parse("2026-11-30T01:05:00Z");

    private static Order cash() {
        return AppOrderFixtures.placedDelivery();
    }

    private static Order gcash() {
        return AppOrderFixtures.placementBuilder().build(
                AppOrderFixtures.deliveryDraft().withPaymentMethod(PaymentMethod.GCASH),
                com.h2ok.prannsss.app.domain.SeedCatalog.catalog(), AppOrderFixtures.settings(),
                AppOrderFixtures.customer(false, 0L, 0L), AppOrderFixtures.buyer());
    }

    /** An older one-off demo order that was PAID when it was placed (before PROCESSING existed). */
    private static Order legacyPaidGcash() {
        return gcash().toBuilder().paymentStatus(PaymentStatus.PAID).build();
    }

    @Test
    public void totalMustEqualSubtotalPlusFeesAndDeposit() {
        Order.Builder b = cash().toBuilder();
        assertThrows(IllegalArgumentException.class, () -> b.totalCentavos(9_000L).build());
        assertThrows(IllegalArgumentException.class, () -> b.totalCentavos(13_000L).build());
        assertEquals(12_000L, cash().getTotalCentavos());
    }

    @Test
    public void walkInTotalMustEqualSubtotalToo() {
        Order walkIn = new Order.Builder().number(OrderNumber.pending("ABC123")).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED).paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .lines(List.of(com.h2ok.prannsss.app.domain.model.OrderLine.of(
                        com.h2ok.prannsss.app.domain.LineKind.ADDON, "cap", "Cap", 1, 500L)))
                .subtotalCentavos(500L).totalCentavos(500L).createdAt(AppOrderFixtures.NOW)
                .statusHistory(List.of()).build();
        assertThrows(IllegalArgumentException.class, () -> walkIn.toBuilder().totalCentavos(600L).build());
        assertThrows(IllegalArgumentException.class,
                () -> walkIn.toBuilder().buyerUid("buyer1").build());
    }

    @Test
    public void deliveryAndFetchNeedAnAddressAndASlot() {
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder().deliveryAddress(null).build());
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder().slot(null, null).build());
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder()
                .fulfilment(Fulfilment.FETCH_REFILL).deliveryFeeCentavos(0L).fetchFeeCentavos(3_000L)
                .deliveryAddress(null).build());
    }

    @Test
    public void pickupHasNoAddressAndAnOptionalSlot() {
        Order pickup = cash().toBuilder().fulfilment(Fulfilment.PICKUP).deliveryFeeCentavos(0L)
                .totalCentavos(9_000L).deliveryAddress(null).build();
        assertNull(pickup.getDeliveryAddress());
        assertTrue(pickup.getSlotStart() != null);
        assertNull(pickup.toBuilder().slot(null, null).build().getSlotStart());
        assertThrows(IllegalArgumentException.class, () -> pickup.toBuilder()
                .deliveryAddress(AppOrderFixtures.address()).build());
    }

    @Test
    public void aDeliveryFeeNeedsDeliveryAndADepositNeedsBorrowedGallons() {
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder().fulfilment(Fulfilment.FETCH_REFILL).build());
        assertThrows(IllegalArgumentException.class,
                () -> cash().toBuilder().depositCentavos(15_000L).totalCentavos(27_000L).build());
    }

    @Test
    public void anAppOrderNeedsABuyerAndACustomer() {
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder().buyerUid(null).build());
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder().customer(null, null).build());
    }

    @Test
    public void aPendingOrderIsUnpaidOrPaidOnlyByDemoEwallet() {
        assertEquals(PaymentStatus.UNPAID, cash().getPaymentStatus());
        assertEquals(PaymentStatus.PROCESSING, gcash().getPaymentStatus());
        assertEquals(PaymentStatus.PAID, legacyPaidGcash().getPaymentStatus());
        assertThrows(IllegalArgumentException.class,
                () -> cash().toBuilder().paymentStatus(PaymentStatus.PAID).build());
        assertThrows(IllegalArgumentException.class,
                () -> gcash().toBuilder().paymentStatus(PaymentStatus.UNPAID).build());
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder()
                .paymentMethod(PaymentMethod.UTANG).paymentStatus(PaymentStatus.ON_CREDIT).build());
    }

    @Test
    public void utangOrderIsUnpaidWithMethodUtang() {
        Order utang = cash().toBuilder().paymentMethod(PaymentMethod.UTANG).build();
        assertEquals(PaymentStatus.UNPAID, utang.getPaymentStatus());
        assertEquals(PaymentMethod.UTANG, utang.getPaymentMethod());
    }

    @Test
    public void cancelWorksOnlyFromPending() {
        Order cancelled = cash().cancelled(LATER);
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(LATER, cancelled.getCancelledAt());
        assertEquals(2, cancelled.getStatusHistory().size());
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatusHistory().get(1).getStatus());
        assertFalse(cancelled.isCancellable());
        assertThrows(IllegalStateException.class, () -> cancelled.cancelled(LATER));
        for (OrderStatus status : new OrderStatus[] {OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DECLINED}) {
            Order moved = cash().toBuilder().status(status).build();
            assertThrows(status.name(), IllegalStateException.class, () -> moved.cancelled(LATER));
        }
    }

    @Test
    public void cancelledTimeGoesWithTheCancelledStatus() {
        assertThrows(IllegalArgumentException.class, () -> cash().toBuilder().cancelledAt(LATER).build());
        assertThrows(IllegalArgumentException.class,
                () -> cash().toBuilder().status(OrderStatus.CANCELLED).build());
    }

    @Test
    public void aCancelledOrderIsNotCancellableAgainButKeepsItsData() {
        Order cancelled = gcash().cancelled(LATER);
        assertEquals(gcash().getPaymentRef(), cancelled.getPaymentRef());
        assertEquals(PaymentStatus.REFUNDED, cancelled.getPaymentStatus());
        assertEquals(PaymentStatus.PAID, legacyPaidGcash().cancelled(LATER).getPaymentStatus());
    }

    @Test
    public void refundedDemoIsDemoPaidAndCancelledOrDeclined() {
        assertFalse(gcash().isRefundedDemo());
        assertTrue(gcash().cancelled(LATER).isRefundedDemo());
        assertTrue(legacyPaidGcash().cancelled(LATER).isRefundedDemo());
        assertTrue(legacyPaidGcash().toBuilder().status(OrderStatus.DECLINED).build().isRefundedDemo());
        assertFalse(cash().cancelled(LATER).isRefundedDemo());
        assertFalse(gcash().toBuilder().status(OrderStatus.ACCEPTED).build().isRefundedDemo());
    }
}
