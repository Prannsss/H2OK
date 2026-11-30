package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

public class SaleReversalTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final Instant LATER = Instant.parse("2026-11-30T11:00:00Z");

    private final SaleBuilder builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(),
            Clock.fixed(NOW, ZoneOffset.UTC), new Random(1));
    private final SaleReversal reversal = new SaleReversal();

    private static Cart cart() {
        return Cart.empty().add(CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 1))
                .add(CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 1))
                .add(CartLine.addon(SeedCatalog.CAP, 1));
    }

    private SaleDraft sale(Catalog catalog, Payment payment) {
        return builder.build(cart(), catalog, SeedCatalog.fees(), payment);
    }

    private static Order saved(SaleDraft draft) {
        return draft.getOrder().withId("order1");
    }

    private static Map<String, Quantity> sum(List<StockMovement> a, List<StockMovement> b) {
        Map<String, Quantity> net = new TreeMap<>();
        for (StockMovement m : a) {
            net.merge(m.getItemId(), m.getQty(), Quantity::plus);
        }
        for (StockMovement m : b) {
            net.merge(m.getItemId(), m.getQty(), Quantity::plus);
        }
        return net;
    }

    @Test
    public void voidPutsBackExactlyWhatTheSaleTook() {
        SaleDraft draft = sale(SeedCatalog.catalog(), Payment.cash(10_000L));
        SaleReversal.Reversal result = reversal.reverse(saved(draft), VoidReason.WRONG_ITEM, null, LATER);

        assertEquals(draft.getStockMovements().size(), result.getStockMovements().size());
        for (StockMovement m : result.getStockMovements()) {
            assertEquals(StockMovementType.VOID_REVERSAL, m.getType());
            assertEquals(LATER, m.getAt());
        }
        for (Quantity net : sum(draft.getStockMovements(), result.getStockMovements()).values()) {
            assertEquals(Quantity.ZERO, net);
        }
        assertNull(result.getCreditEntry());
    }

    @Test
    public void voidReversesWhatWasDeductedEvenIfARecipeChangedLater() {
        SaleDraft draft = sale(SeedCatalog.catalog(), Payment.cash(10_000L));
        Order order = saved(draft);

        // The recipe changes after the sale: the reversal must not look at it.
        RefillPrice changed = RefillPrice.of(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 3_000L, true,
                Recipe.of(Map.of(SeedCatalog.ITEM_CAPS, Quantity.ofUnits(5))));
        Catalog newCatalog = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.replace(SeedCatalog.prices(), p -> p.getId().equals(changed.getId()), changed),
                SeedCatalog.addons());
        assertEquals(Quantity.ofUnits(11),
                new StockCalculator().stockUsed(newCatalog, cart().lines()).get(SeedCatalog.ITEM_CAPS));

        SaleReversal.Reversal result = reversal.reverse(order, VoidReason.CUSTOMER_RETURNED, null, LATER);
        for (Quantity net : sum(draft.getStockMovements(), result.getStockMovements()).values()) {
            assertEquals(Quantity.ZERO, net);
        }
    }

    @Test
    public void voidedOrderIsVoidedWithReasonAndTime() {
        Order order = saved(sale(SeedCatalog.catalog(), Payment.cash(10_000L)));
        Order voided = reversal.reverse(order, VoidReason.OTHER, "Typed wrong", LATER).getVoidedOrder();
        assertEquals(OrderStatus.VOIDED, voided.getStatus());
        assertEquals(VoidReason.OTHER, voided.getVoidReason());
        assertEquals("Typed wrong", voided.getVoidNote());
        assertEquals(LATER, voided.getVoidedAt());
        assertEquals(order.getTotalCentavos(), voided.getTotalCentavos());
    }

    @Test
    public void utangVoidTakesTheChargeBackOff() {
        Customer ana = Customer.of("c1", "Ana", null, true, 50_000L, 10_000L, 0L, 0, NOW);
        SaleDraft draft = sale(SeedCatalog.catalog(), Payment.utang(ana));
        CreditEntry charge = draft.getCreditEntry();

        SaleReversal.Reversal result = reversal.reverse(saved(draft), VoidReason.WRONG_AMOUNT, null, LATER);
        CreditEntry adjust = result.getCreditEntry();
        assertEquals(CreditEntryType.ADJUST, adjust.getType());
        assertEquals("c1", adjust.getCustomerId());
        assertEquals("order1", adjust.getOrderId());
        assertEquals(LATER, adjust.getAt());
        assertEquals(0L, charge.getAmountCentavos() + adjust.getAmountCentavos());
    }

    @Test
    public void onlyCompletedOrdersCanBeVoided() {
        Order order = saved(sale(SeedCatalog.catalog(), Payment.cash(10_000L)));
        Order voided = reversal.reverse(order, VoidReason.WRONG_ITEM, null, LATER).getVoidedOrder();
        assertThrows(IllegalStateException.class,
                () -> reversal.reverse(voided, VoidReason.WRONG_ITEM, null, LATER));
    }

    @Test
    public void otherReasonNeedsANote() {
        Order order = saved(sale(SeedCatalog.catalog(), Payment.cash(10_000L)));
        assertThrows(IllegalArgumentException.class, () -> reversal.reverse(order, VoidReason.OTHER, "  ", LATER));
        assertThrows(IllegalArgumentException.class, () -> reversal.reverse(order, VoidReason.OTHER, null, LATER));
    }
}
