package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.Payment;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

public class OrderCompletedAtTest {

    private static final Instant AT = Instant.parse("2026-12-01T03:00:00Z");

    private static Order outForDelivery() {
        return HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY), OrderStatus.OUT_FOR_DELIVERY);
    }

    @Test
    public void anOrderThatIsNotCompletedHasNoCompletedAt() {
        assertNull(HandlingFixtures.pending(Fulfilment.DELIVERY).getCompletedAt());
        assertNull(outForDelivery().getCompletedAt());
    }

    @Test
    public void completingSetsCompletedAtToTheGivenTime() {
        Order done = outForDelivery().completed(Settlement.cash(null), AT);
        assertEquals(AT, done.getCompletedAt());
        assertEquals(OrderStatus.COMPLETED, done.getStatus());
    }

    @Test
    public void utangAndDemoSettlementsSetItToo() {
        Order credit = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.UTANG, 0),
                OrderStatus.OUT_FOR_DELIVERY).completed(Settlement.utang(), AT);
        assertEquals(AT, credit.getCompletedAt());
        Order demo = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.GCASH, 0),
                OrderStatus.OUT_FOR_DELIVERY).completed(Settlement.alreadyPaid(), AT);
        assertEquals(AT, demo.getCompletedAt());
    }

    @Test
    public void toBuilderKeepsCompletedAtAndTheBuilderCanSetIt() {
        Order done = outForDelivery().completed(Settlement.cash(null), AT);
        assertEquals(AT, done.toBuilder().build().getCompletedAt());
        Instant other = AT.plusSeconds(60);
        assertEquals(other, done.toBuilder().completedAt(other).build().getCompletedAt());
        assertNull(done.toBuilder().completedAt(null).build().getCompletedAt());
    }

    @Test
    public void voidingKeepsCompletedAt() {
        Order done = outForDelivery().completed(Settlement.cash(null), AT);
        Order voided = done.voided(VoidReason.WRONG_ITEM, null, AT.plusSeconds(600));
        assertEquals(AT, voided.getCompletedAt());
    }

    @Test
    public void equalsHashCodeAndToStringUseCompletedAt() {
        Order done = outForDelivery().completed(Settlement.cash(null), AT);
        Order same = done.toBuilder().build();
        Order different = done.toBuilder().completedAt(AT.plusSeconds(1)).build();
        assertEquals(done, same);
        assertEquals(done.hashCode(), same.hashCode());
        assertNotEquals(done, different);
        assertNotEquals(done, done.toBuilder().completedAt(null).build());
        assertTrue(done.toString().contains("completedAt=" + AT));
    }

    @Test
    public void walkInSalesCarryTheirSaleTime() {
        SaleBuilder builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(),
                Clock.fixed(AT, ZoneOffset.UTC), new Random(1));
        Cart cart = Cart.empty().add(CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 1));
        Order order = builder.build(cart, SeedCatalog.catalog(), SeedCatalog.fees(), Payment.cash(10_000L))
                .getOrder();
        assertEquals(AT, order.getCompletedAt());
        assertEquals(order.getCreatedAt(), order.getCompletedAt());
    }
}
