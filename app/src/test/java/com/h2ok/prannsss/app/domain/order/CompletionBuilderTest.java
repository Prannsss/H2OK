package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.ChangeCalculator;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.TreeMap;

public class CompletionBuilderTest {

    private static final Instant DONE_AT = Instant.parse("2026-11-30T05:00:00Z");

    private final CompletionBuilder builder = new CompletionBuilder(new StockCalculator(),
            Clock.fixed(DONE_AT, ZoneOffset.UTC));
    private final Catalog catalog = SeedCatalog.catalog();

    private static Order outForDelivery(PaymentMethod method, int borrowed) {
        return HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY, method, borrowed),
                OrderStatus.OUT_FOR_DELIVERY);
    }

    private static Map<String, Quantity> expectedStock() {
        Map<String, Quantity> stock = new TreeMap<>();
        stock.put(SeedCatalog.ITEM_CAPS, Quantity.ofUnits(3));
        stock.put(SeedCatalog.ITEM_SEALS, Quantity.ofUnits(3));
        stock.put(SeedCatalog.ITEM_PURIFIED, Quantity.parse("56.7"));
        return stock;
    }

    @Test
    public void cashWithoutCashReceivedIsPaidWithNoChange() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        CompletionResult result = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L),
                Settlement.cash(null));
        Order done = result.getOrder();
        assertEquals(OrderStatus.COMPLETED, done.getStatus());
        assertEquals(PaymentStatus.PAID, done.getPaymentStatus());
        assertEquals(PaymentMethod.CASH, done.getPaymentMethod());
        assertNull(done.getCashReceivedCentavos());
        assertNull(done.getChangeCentavos());
        assertEquals(order.getId(), done.getId());
        assertEquals(DONE_AT, done.getStatusHistory().get(done.getStatusHistory().size() - 1).getAt());
        assertNull(result.getCreditEntry());
        assertNull(result.getContainerEntry());
        assertEquals(0L, result.getBalanceDeltaCentavos());
        assertEquals(order.getTotalCentavos(), result.getSpentDeltaCentavos());
        assertEquals(1, result.getOrderCountDelta());
        assertEquals(0, result.getGallonsHeldDelta());
    }

    @Test
    public void cashWithCashReceivedGivesChange() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        long cash = order.getTotalCentavos() + 4_500L;
        Order done = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L), Settlement.cash(cash))
                .getOrder();
        assertEquals(Long.valueOf(cash), done.getCashReceivedCentavos());
        assertEquals(Long.valueOf(4_500L), done.getChangeCentavos());
    }

    @Test
    public void exactCashHasZeroChange() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        Order done = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L),
                Settlement.cash(order.getTotalCentavos())).getOrder();
        assertEquals(Long.valueOf(0L), done.getChangeCentavos());
    }

    @Test
    public void cashBelowTheTotalIsRefused() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        assertThrows(ChangeCalculator.InsufficientCashException.class, () -> builder.build(order, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.cash(order.getTotalCentavos() - 1)));
    }

    @Test
    public void demoOrderStaysPaidWithItsReference() {
        Order order = outForDelivery(PaymentMethod.GCASH, 0);
        CompletionResult result = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L),
                Settlement.alreadyPaid());
        assertEquals(PaymentStatus.PAID, result.getOrder().getPaymentStatus());
        assertEquals(PaymentMethod.GCASH, result.getOrder().getPaymentMethod());
        assertEquals(order.getPaymentRef(), result.getOrder().getPaymentRef());
        assertNull(result.getCreditEntry());
    }

    @Test
    public void demoOrderCannotBeSettledInCashOrAnUnpaidOrderAsAlreadyPaid() {
        Order demo = outForDelivery(PaymentMethod.MAYA, 0);
        assertThrows(IllegalArgumentException.class, () -> builder.build(demo, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.cash(null)));
        assertThrows(IllegalArgumentException.class, () -> builder.build(demo, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.utang()));
        Order cash = outForDelivery(PaymentMethod.CASH, 0);
        assertThrows(IllegalArgumentException.class, () -> builder.build(cash, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.alreadyPaid()));
    }

    @Test
    public void utangWithinTheLimitChargesTheCustomer() {
        Order order = outForDelivery(PaymentMethod.UTANG, 0);
        Customer customer = HandlingFixtures.creditCustomer(10_000L);
        CompletionResult result = builder.build(order, catalog, customer, Settlement.utang());
        assertEquals(PaymentStatus.ON_CREDIT, result.getOrder().getPaymentStatus());
        assertEquals(PaymentMethod.UTANG, result.getOrder().getPaymentMethod());
        assertNotNull(result.getCreditEntry());
        assertEquals(CreditEntryType.CHARGE, result.getCreditEntry().getType());
        assertEquals(order.getTotalCentavos(), result.getCreditEntry().getAmountCentavos());
        assertEquals(customer.getId(), result.getCreditEntry().getCustomerId());
        assertEquals(order.getId(), result.getCreditEntry().getOrderId());
        assertEquals(order.getTotalCentavos(), result.getBalanceDeltaCentavos());
        assertTrue(result.getBalanceDeltaCentavos() > 0);
    }

    @Test
    public void utangExactlyAtTheLimitIsAllowed() {
        Order order = outForDelivery(PaymentMethod.UTANG, 0);
        long balance = 50_000L - order.getTotalCentavos();
        CompletionResult result = builder.build(order, catalog, HandlingFixtures.creditCustomer(balance),
                Settlement.utang());
        assertEquals(PaymentStatus.ON_CREDIT, result.getOrder().getPaymentStatus());
    }

    @Test
    public void utangOverTheLimitIsRefused() {
        Order order = outForDelivery(PaymentMethod.UTANG, 0);
        long balance = 50_000L - order.getTotalCentavos() + 1;
        CreditRefusedException e = assertThrows(CreditRefusedException.class, () -> builder.build(order, catalog,
                HandlingFixtures.creditCustomer(balance), Settlement.utang()));
        assertEquals(CreditCheck.Outcome.OVER_LIMIT, e.getCheck().getOutcome());
    }

    @Test
    public void utangWithCreditOffIsRefused() {
        Order order = outForDelivery(PaymentMethod.UTANG, 0);
        Customer off = com.h2ok.prannsss.app.domain.order.AppOrderFixtures.customer(false, 50_000L, 0L);
        CreditRefusedException e = assertThrows(CreditRefusedException.class,
                () -> builder.build(order, catalog, off, Settlement.utang()));
        assertEquals(CreditCheck.Outcome.CREDIT_OFF, e.getCheck().getOutcome());
    }

    @Test
    public void ownerCanCollectCashForAnUtangOrderThatIsOverTheLimit() {
        Order order = outForDelivery(PaymentMethod.UTANG, 0);
        Customer nearLimit = HandlingFixtures.creditCustomer(49_999L);
        CompletionResult result = builder.build(order, catalog, nearLimit, Settlement.cash(null));
        assertEquals(PaymentMethod.CASH, result.getOrder().getPaymentMethod());
        assertEquals(PaymentStatus.PAID, result.getOrder().getPaymentStatus());
        assertNull(result.getCreditEntry());
        assertEquals(0L, result.getBalanceDeltaCentavos());
    }

    @Test
    public void stockMovementsMatchTheRecipesAndAreCapturedOnTheOrder() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        CompletionResult result = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L),
                Settlement.cash(null));
        assertEquals(expectedStock(), result.getOrder().getStockUsed());
        Map<String, Quantity> moved = new TreeMap<>();
        for (StockMovement m : result.getStockMovements()) {
            assertEquals(StockMovementType.SALE, m.getType());
            assertEquals(DONE_AT, m.getAt());
            assertTrue(m.getNote().contains(order.getNumber().getValue()));
            moved.put(m.getItemId(), m.getQty().negate());
        }
        assertEquals(expectedStock(), moved);
    }

    @Test
    public void addOnLinesUseTheirRecipes() {
        Order base = outForDelivery(PaymentMethod.CASH, 0);
        com.h2ok.prannsss.app.domain.model.OrderLine cap = com.h2ok.prannsss.app.domain.model.OrderLine.of(
                com.h2ok.prannsss.app.domain.LineKind.ADDON, SeedCatalog.CAP, "Cap", 2, 500L);
        Order order = base.toBuilder().lines(java.util.List.of(cap)).subtotalCentavos(1_000L)
                .deliveryFeeCentavos(0L).depositCentavos(0L).borrowedGallons(0).totalCentavos(1_000L).build();
        Order done = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L), Settlement.cash(null))
                .getOrder();
        assertEquals(Map.of(SeedCatalog.ITEM_CAPS, Quantity.ofUnits(2)), done.getStockUsed());
    }

    @Test
    public void borrowedGallonsBecomeALendWithTheDeposit() {
        Order order = outForDelivery(PaymentMethod.CASH, 2);
        assertTrue(order.getDepositCentavos() > 0);
        CompletionResult result = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L),
                Settlement.cash(null));
        assertNotNull(result.getContainerEntry());
        assertEquals(ContainerEntryType.LEND, result.getContainerEntry().getType());
        assertEquals(2, result.getContainerEntry().getQty());
        assertEquals(order.getDepositCentavos(), result.getContainerEntry().getDepositCentavos());
        assertEquals(order.getId(), result.getContainerEntry().getOrderId());
        assertEquals(HandlingFixtures.creditCustomer(0L).getId(), result.getContainerEntry().getCustomerId());
        assertEquals(2, result.getGallonsHeldDelta());
        assertEquals(DONE_AT, result.getContainerEntry().getAt());
    }

    @Test
    public void pickupOrdersCompleteFromReadyForPickup() {
        Order order = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.PICKUP), OrderStatus.READY_FOR_PICKUP);
        CompletionResult result = builder.build(order, catalog, HandlingFixtures.creditCustomer(0L),
                Settlement.cash(null));
        assertEquals(OrderStatus.COMPLETED, result.getOrder().getStatus());
    }

    @Test
    public void refusesOrdersThatAreNotReady() {
        Order preparing = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.DELIVERY), OrderStatus.PREPARING);
        assertThrows(IllegalStateException.class, () -> builder.build(preparing, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.cash(null)));
        Order wrongHandover = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.PICKUP),
                OrderStatus.OUT_FOR_DELIVERY);
        assertThrows(IllegalStateException.class, () -> builder.build(wrongHandover, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.cash(null)));
    }

    @Test
    public void refusesAnotherCustomerAndAnUnsavedOrder() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        Customer other = Customer.of("someoneElse", "Other", null, true, 50_000L, 0L, 0L, 0, AppOrderFixtures.NOW);
        assertThrows(IllegalArgumentException.class,
                () -> builder.build(order, catalog, other, Settlement.cash(null)));
        Order unsaved = order.withId(Order.NEW_ID);
        assertThrows(IllegalArgumentException.class, () -> builder.build(unsaved, catalog,
                HandlingFixtures.creditCustomer(0L), Settlement.cash(null)));
    }

    private Order completeWith(Catalog cat, Order order) {
        return builder.build(order, cat, HandlingFixtures.creditCustomer(0L), Settlement.cash(null)).getOrder();
    }

    private static <T> java.util.List<T> swap(java.util.List<T> list, java.util.function.Predicate<T> match,
            java.util.function.UnaryOperator<T> change) {
        java.util.List<T> copy = new java.util.ArrayList<>(list);
        for (int i = 0; i < copy.size(); i++) {
            if (match.test(copy.get(i))) {
                copy.set(i, change.apply(copy.get(i)));
            }
        }
        return copy;
    }

    @Test
    public void stillCompletesWithTheRightStockAfterProductsWereSwitchedOff() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        Catalog off = Catalog.of(
                swap(SeedCatalog.sizes(), s -> s.getId().equals(SeedCatalog.ROUND5), s -> s.withActive(false)),
                swap(SeedCatalog.types(), w -> w.getId().equals(SeedCatalog.PURIFIED), w -> w.withActive(false)),
                swap(SeedCatalog.prices(), p -> p.getSizeId().equals(SeedCatalog.ROUND5)
                        && p.getWaterTypeId().equals(SeedCatalog.PURIFIED), p -> p.withActive(false).withPrice(9_999L)),
                SeedCatalog.addons());
        assertEquals(expectedStock(), completeWith(off, order).getStockUsed());
    }

    @Test
    public void inactiveAddOnStillDeductsItsStock() {
        Order base = outForDelivery(PaymentMethod.CASH, 0);
        com.h2ok.prannsss.app.domain.model.OrderLine cap = com.h2ok.prannsss.app.domain.model.OrderLine.of(
                com.h2ok.prannsss.app.domain.LineKind.ADDON, SeedCatalog.CAP, "Cap", 2, 500L);
        Order order = base.toBuilder().lines(java.util.List.of(cap)).subtotalCentavos(1_000L)
                .deliveryFeeCentavos(0L).depositCentavos(0L).borrowedGallons(0).totalCentavos(1_000L).build();
        Catalog off = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(), SeedCatalog.prices(),
                swap(SeedCatalog.addons(), a -> a.getId().equals(SeedCatalog.CAP), a -> a.withActive(false)));
        assertEquals(Map.of(SeedCatalog.ITEM_CAPS, Quantity.ofUnits(2)), completeWith(off, order).getStockUsed());
    }

    @Test
    public void lineMissingFromTheCatalogDeductsNothingAndDoesNotFail() {
        Order order = outForDelivery(PaymentMethod.CASH, 0);
        Catalog noPrice = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.prices().stream().filter(p -> !(p.getSizeId().equals(SeedCatalog.ROUND5)
                        && p.getWaterTypeId().equals(SeedCatalog.PURIFIED))).collect(
                                java.util.stream.Collectors.toList()), SeedCatalog.addons());
        CompletionResult result = builder.build(order, noPrice, HandlingFixtures.creditCustomer(0L),
                Settlement.cash(null));
        assertEquals(OrderStatus.COMPLETED, result.getOrder().getStatus());
        assertTrue(result.getOrder().getStockUsed().isEmpty());
        assertTrue(result.getStockMovements().isEmpty());
    }

    @Test
    public void missingAddOnDeductsNothingWhileOtherLinesStillCount() {
        Order base = outForDelivery(PaymentMethod.CASH, 0);
        com.h2ok.prannsss.app.domain.model.OrderLine ghost = com.h2ok.prannsss.app.domain.model.OrderLine.of(
                com.h2ok.prannsss.app.domain.LineKind.ADDON, "ghost", "Ghost", 1, 100L);
        java.util.List<com.h2ok.prannsss.app.domain.model.OrderLine> lines = new java.util.ArrayList<>(
                base.getLines());
        lines.add(ghost);
        Order order = base.toBuilder().lines(lines).subtotalCentavos(base.getSubtotalCentavos() + 100L)
                .totalCentavos(base.getTotalCentavos() + 100L).build();
        assertEquals(expectedStock(), completeWith(catalog, order).getStockUsed());
    }
}
