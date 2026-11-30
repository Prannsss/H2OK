package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

public class SaleBuilderTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final CartLine ROUND_PURIFIED = CartLine.refill(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 1);
    private static final CartLine CAP = CartLine.addon(SeedCatalog.CAP, 1);

    private final SaleBuilder builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(),
            Clock.fixed(NOW, ZoneOffset.UTC), new Random(42));

    /** The section 3.4 walk-in: 2 round 5-gal purified plus 1 cap. */
    private static Cart walkInCart() {
        return Cart.empty().add(ROUND_PURIFIED).add(ROUND_PURIFIED).add(CAP);
    }

    private static Customer customer(boolean enabled, long limit, long balance) {
        return Customer.of("c1", "Ana Reyes", null, enabled, limit, balance, 0L, 0, NOW);
    }

    private SaleDraft build(Cart cart, Payment payment) {
        return builder.build(cart, SeedCatalog.catalog(), SeedCatalog.fees(), payment);
    }

    @Test
    public void walkInCashSaleGivesPesos65AndChange35() {
        SaleDraft draft = build(walkInCart(), Payment.cash(10_000L));
        Order order = draft.getOrder();
        assertEquals(6_500L, order.getTotalCentavos());
        assertEquals(6_500L, order.getSubtotalCentavos());
        assertEquals(Long.valueOf(10_000L), order.getCashReceivedCentavos());
        assertEquals(Long.valueOf(3_500L), order.getChangeCentavos());
        assertEquals(Channel.WALK_IN, order.getChannel());
        assertEquals(Fulfilment.PICKUP, order.getFulfilment());
        assertEquals(OrderStatus.COMPLETED, order.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(PaymentMethod.CASH, order.getPaymentMethod());
        assertFalse(order.isDemoPayment());
        assertNull(order.getPaymentRef());
        assertNull(draft.getCreditEntry());
        assertEquals(Order.NEW_ID, order.getId());
        assertEquals(NOW, order.getCreatedAt());
        assertEquals(List.of(new StatusChange(OrderStatus.COMPLETED, NOW)), order.getStatusHistory());
    }

    @Test
    public void orderHasPendingNumberAndLineSnapshots() {
        Order order = build(walkInCart(), Payment.cash(10_000L)).getOrder();
        assertTrue(order.isNumberPending());
        assertTrue(order.getNumber().getValue().matches("OFF-[A-Z0-9]{6}"));
        assertEquals(2, order.getLines().size());
        assertEquals("Round 5-gal · Purified", order.getLines().get(0).getName());
        assertEquals(2, order.getLines().get(0).getQty());
        assertEquals(3_000L, order.getLines().get(0).getUnitPriceCentavos());
        assertEquals("Cap", order.getLines().get(1).getName());
        assertEquals(500L, order.getLines().get(1).getUnitPriceCentavos());
    }

    @Test
    public void saleDeductsRecipeStockAndRecordsItOnTheOrder() {
        SaleDraft draft = build(walkInCart(), Payment.cash(10_000L));
        // 2 refills use 1 cap + 1 seal + 18.9 L each, plus the cap add-on.
        assertEquals(Quantity.ofUnits(3), draft.getOrder().getStockUsed().get(SeedCatalog.ITEM_CAPS));
        assertEquals(Quantity.ofUnits(2), draft.getOrder().getStockUsed().get(SeedCatalog.ITEM_SEALS));
        assertEquals(Quantity.parse("37.8"), draft.getOrder().getStockUsed().get(SeedCatalog.ITEM_PURIFIED));
        assertEquals(3, draft.getStockMovements().size());
        for (StockMovement m : draft.getStockMovements()) {
            assertEquals(StockMovementType.SALE, m.getType());
            assertEquals(NOW, m.getAt());
            assertEquals(draft.getOrder().getStockUsed().get(m.getItemId()).negate(), m.getQty());
        }
    }

    @Test
    public void notEnoughCashIsRefused() {
        assertThrows(ChangeCalculator.InsufficientCashException.class,
                () -> build(walkInCart(), Payment.cash(6_000L)));
    }

    @Test
    public void exactCashGivesZeroChange() {
        Order order = build(walkInCart(), Payment.cash(6_500L)).getOrder();
        assertEquals(Long.valueOf(0L), order.getChangeCentavos());
    }

    @Test
    public void emptyCartIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> build(Cart.empty(), Payment.cash(10_000L)));
    }

    @Test
    public void notOfferedLineIsRefused() {
        Cart cart = Cart.empty().add(CartLine.refill(SeedCatalog.JUG4, SeedCatalog.MINERAL, 1));
        assertThrows(NotOfferedException.class, () -> build(cart, Payment.cash(10_000L)));
    }

    @Test
    public void gcashSaleIsPaidWithDemoReference() {
        Order order = build(walkInCart(), Payment.eWallet(PaymentMethod.GCASH)).getOrder();
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertTrue(order.isDemoPayment());
        assertTrue(order.getPaymentRef(), order.getPaymentRef().matches("GC-DEMO-[A-Z0-9]{6}"));
        assertNull(order.getCashReceivedCentavos());
        assertNull(order.getChangeCentavos());
    }

    @Test
    public void mayaSaleGetsMyDemoReference() {
        Order order = build(walkInCart(), Payment.eWallet(PaymentMethod.MAYA)).getOrder();
        assertTrue(order.getPaymentRef().startsWith("MY-DEMO-"));
    }

    @Test
    public void utangSaleIsOnCreditWithChargeEntry() {
        SaleDraft draft = build(walkInCart(), Payment.utang(customer(true, 50_000L, 10_000L)));
        Order order = draft.getOrder();
        assertEquals(PaymentStatus.ON_CREDIT, order.getPaymentStatus());
        assertEquals(PaymentMethod.UTANG, order.getPaymentMethod());
        assertEquals("c1", order.getCustomerId());
        assertEquals("Ana Reyes", order.getCustomerName());
        assertEquals(CreditEntryType.CHARGE, draft.getCreditEntry().getType());
        assertEquals(6_500L, draft.getCreditEntry().getAmountCentavos());
        assertEquals("c1", draft.getCreditEntry().getCustomerId());
        assertNull(draft.getCreditEntry().getOrderId());
    }

    @Test
    public void utangOverTheLimitIsRefused() {
        CreditRefusedException e = assertThrows(CreditRefusedException.class,
                () -> build(walkInCart(), Payment.utang(customer(true, 50_000L, 45_000L))));
        assertEquals(CreditCheck.Outcome.OVER_LIMIT, e.getCheck().getOutcome());
        assertEquals(51_500L, e.getCheck().getWouldBeBalanceCentavos());
    }

    @Test
    public void utangWithCreditOffIsRefused() {
        CreditRefusedException e = assertThrows(CreditRefusedException.class,
                () -> build(walkInCart(), Payment.utang(customer(false, 50_000L, 0L))));
        assertEquals(CreditCheck.Outcome.CREDIT_OFF, e.getCheck().getOutcome());
    }

    @Test
    public void cashSaleCanRecordTheCustomer() {
        Order order = build(walkInCart(), Payment.cash(10_000L).forCustomer(customer(false, 0L, 0L))).getOrder();
        assertEquals("c1", order.getCustomerId());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
    }

    @Test
    public void priceChangeAfterTheSaleDoesNotAlterTheOrder() {
        Order order = build(walkInCart(), Payment.cash(10_000L)).getOrder();
        Order before = order.toBuilder().build();

        List<RefillPrice> prices = SeedCatalog.replace(SeedCatalog.prices(),
                p -> p.getId().equals(RefillPrice.idFor(SeedCatalog.ROUND5, SeedCatalog.PURIFIED)),
                RefillPrice.of(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 9_900L, true,
                        SeedCatalog.price(SeedCatalog.ROUND5, SeedCatalog.PURIFIED).getRecipe()));
        Catalog changed = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(), prices, SeedCatalog.addons());
        SaleDraft later = builder.build(walkInCart(), changed, SeedCatalog.fees(), Payment.cash(30_000L));

        assertEquals(before, order);
        assertEquals(6_500L, order.getTotalCentavos());
        assertEquals(3_000L, order.getLines().get(0).getUnitPriceCentavos());
        assertEquals(20_300L, later.getOrder().getTotalCentavos());
    }

    @Test
    public void sameCartTwiceGivesDifferentPendingNumbers() {
        SaleDraft a = build(walkInCart(), Payment.cash(10_000L));
        SaleDraft b = build(walkInCart(), Payment.cash(10_000L));
        assertFalse(a.getOrder().getNumber().equals(b.getOrder().getNumber()));
    }
}
