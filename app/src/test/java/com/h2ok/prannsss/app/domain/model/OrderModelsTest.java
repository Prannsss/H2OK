package com.h2ok.prannsss.app.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.LineKind;

import org.junit.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class OrderModelsTest {

    private static final Instant T0 = Instant.parse("2026-11-30T09:00:00Z");
    private static final Instant T1 = Instant.parse("2026-11-30T10:00:00Z");

    private static Order.Builder cashSale() {
        return new Order.Builder()
                .number(OrderNumber.assigned(42))
                .channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP)
                .status(OrderStatus.COMPLETED)
                .paymentStatus(PaymentStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .cash(10_000L, 3_500L)
                .lines(List.of(OrderLine.of(LineKind.REFILL, "round5_purified", "Round 5-gal · Purified", 2, 3_000L),
                        OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 500L)))
                .subtotalCentavos(6_500L)
                .totalCentavos(6_500L)
                .createdAt(T0)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, T0)))
                .stockUsed(Map.of("caps", Quantity.ofUnits(3)));
    }

    @Test
    public void orderNumberAssignedIsZeroPadded() {
        assertEquals("WR-0042", OrderNumber.assigned(42).getValue());
        assertEquals("WR-0001", OrderNumber.assigned(1).getValue());
        assertEquals("WR-12345", OrderNumber.assigned(12_345).getValue());
        assertFalse(OrderNumber.assigned(42).isPending());
        assertEquals(42, OrderNumber.assigned(42).getSequence());
    }

    @Test
    public void orderNumberPendingHasOffPrefix() {
        OrderNumber n = OrderNumber.pendingRandom(new Random(3));
        assertTrue(n.isPending());
        assertTrue(n.getValue().matches("OFF-[A-Z0-9]{6}"));
        assertThrows(IllegalStateException.class, n::getSequence);
    }

    @Test
    public void orderNumberParsesBothFormsAndRejectsOthers() {
        assertEquals(OrderNumber.assigned(42), OrderNumber.parse("WR-0042"));
        assertEquals(OrderNumber.pending("4F7K2Q"), OrderNumber.parse("OFF-4F7K2Q"));
        assertThrows(IllegalArgumentException.class, () -> OrderNumber.parse("XX-1"));
        assertThrows(IllegalArgumentException.class, () -> OrderNumber.pending("abc"));
        assertThrows(IllegalArgumentException.class, () -> OrderNumber.assigned(0));
    }

    @Test
    public void completedCashOrderBuilds() {
        Order order = cashSale().build();
        assertEquals(6_500L, order.getTotalCentavos());
        assertEquals(3_000L, order.getLines().get(0).getUnitPriceCentavos());
        assertEquals(6_000L, order.getLines().get(0).getLineTotalCentavos());
        assertFalse(order.isNumberPending());
        assertNull(order.getVoidReason());
    }

    @Test
    public void subtotalMustMatchLines() {
        assertThrows(IllegalArgumentException.class, () -> cashSale().subtotalCentavos(6_000L).build());
    }

    @Test
    public void completedOrderCannotBeUnpaid() {
        assertThrows(IllegalArgumentException.class,
                () -> cashSale().paymentStatus(PaymentStatus.UNPAID).cash(null, null).build());
    }

    @Test
    public void cashAndChangeMustAddUpToTheTotal() {
        assertThrows(IllegalArgumentException.class, () -> cashSale().cash(10_000L, 3_000L).build());
    }

    @Test
    public void demoPaymentNeedsReferenceAndOthersMustNotHaveOne() {
        assertThrows(IllegalArgumentException.class, () -> cashSale().cash(null, null)
                .paymentMethod(PaymentMethod.GCASH).build());
        assertThrows(IllegalArgumentException.class, () -> cashSale().paymentRef("GC-DEMO-ABC123").build());
        Order gcash = cashSale().cash(null, null).paymentMethod(PaymentMethod.GCASH)
                .paymentRef("GC-DEMO-ABC123").build();
        assertTrue(gcash.isDemoPayment());
    }

    @Test
    public void onCreditNeedsUtangAndACustomer() {
        assertThrows(IllegalArgumentException.class, () -> cashSale().cash(null, null)
                .paymentMethod(PaymentMethod.UTANG).paymentStatus(PaymentStatus.ON_CREDIT).build());
        Order ok = cashSale().cash(null, null).paymentMethod(PaymentMethod.UTANG)
                .paymentStatus(PaymentStatus.ON_CREDIT).customer("c1", "Ana").build();
        assertEquals("Ana", ok.getCustomerName());
    }

    @Test
    public void completedOrderCanBeVoidedAndOriginalIsUnchanged() {
        Order order = cashSale().build();
        Order voided = order.voided(VoidReason.WRONG_AMOUNT, null, T1);
        assertEquals(OrderStatus.VOIDED, voided.getStatus());
        assertEquals(VoidReason.WRONG_AMOUNT, voided.getVoidReason());
        assertEquals("", voided.getVoidNote());
        assertEquals(T1, voided.getVoidedAt());
        assertEquals(List.of(new StatusChange(OrderStatus.COMPLETED, T0), new StatusChange(OrderStatus.VOIDED, T1)),
                voided.getStatusHistory());
        assertEquals(OrderStatus.COMPLETED, order.getStatus());
        assertNull(order.getVoidedAt());
    }

    @Test
    public void onlyCompletedOrdersCanBeVoided() {
        Order pending = cashSale().status(OrderStatus.PENDING).paymentStatus(PaymentStatus.UNPAID)
                .cash(null, null).build();
        assertThrows(IllegalStateException.class, () -> pending.voided(VoidReason.WRONG_ITEM, null, T1));
        Order voided = cashSale().build().voided(VoidReason.WRONG_ITEM, null, T1);
        assertThrows(IllegalStateException.class, () -> voided.voided(VoidReason.WRONG_ITEM, null, T1));
    }

    @Test
    public void otherReasonNeedsANote() {
        Order order = cashSale().build();
        assertThrows(IllegalArgumentException.class, () -> order.voided(VoidReason.OTHER, null, T1));
        assertThrows(IllegalArgumentException.class, () -> order.voided(VoidReason.OTHER, "   ", T1));
        assertEquals("Spilled", order.voided(VoidReason.OTHER, " Spilled ", T1).getVoidNote());
        assertTrue(VoidReason.OTHER.requiresNote());
        assertFalse(VoidReason.WRONG_ITEM.requiresNote());
    }

    @Test
    public void voidedOrderMustCarryReasonAndTime() {
        assertThrows(IllegalArgumentException.class, () -> cashSale().status(OrderStatus.VOIDED).build());
    }

    @Test
    public void withNumberAndWithIdReturnNewOrders() {
        Order order = cashSale().number(OrderNumber.pending("ABC123")).build();
        Order assigned = order.withNumber(OrderNumber.assigned(7)).withId("o1");
        assertTrue(order.isNumberPending());
        assertEquals("WR-0007", assigned.getNumber().getValue());
        assertEquals("o1", assigned.getId());
    }

    @Test
    public void paymentMethodDemoFlag() {
        assertTrue(PaymentMethod.GCASH.isDemo());
        assertTrue(PaymentMethod.MAYA.isDemo());
        assertFalse(PaymentMethod.CASH.isDemo());
        assertFalse(PaymentMethod.UTANG.isDemo());
    }

    @Test
    public void statusEnumHasAllSection5Statuses() {
        assertEquals(9, OrderStatus.values().length);
    }

    @Test
    public void customerCreateStartsAtZeroWithNewId() {
        Customer c = Customer.create("  Ana Reyes ", PhoneNumber.parse("0917 123 4567"), true,
                Customer.DEFAULT_CREDIT_LIMIT_CENTAVOS, T0);
        assertEquals(Customer.NEW_ID, c.getId());
        assertEquals("Ana Reyes", c.getName());
        assertEquals(0L, c.getBalanceCentavos());
        assertEquals(50_000L, c.availableCredit());
        assertEquals("c9", c.withId("c9").getId());
    }

    @Test
    public void customerRulesAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> Customer.create(" ", null, true, 0L, T0));
        assertThrows(IllegalArgumentException.class, () -> Customer.create("Ana", null, true, -1L, T0));
    }

    @Test
    public void creditEntryAmountSignsFollowTheType() {
        assertEquals(6_500L, CreditEntry.charge("c1", 6_500L, "sale", T0).getAmountCentavos());
        assertThrows(IllegalArgumentException.class, () -> CreditEntry.charge("c1", 0L, "sale", T0));
        assertThrows(IllegalArgumentException.class,
                () -> CreditEntry.restore("e1", "c1", CreditEntryType.PAYMENT, 100L, null, "", T0));
        assertEquals(-100L, CreditEntry.restore("e1", "c1", CreditEntryType.PAYMENT, -100L, null, "", T0)
                .getAmountCentavos());
        assertThrows(IllegalArgumentException.class, () -> CreditEntry.adjust("c1", 0L, null, "x", T0));
        assertThrows(IllegalArgumentException.class, () -> CreditEntry.adjust("c1", -100L, null, " ", T0));
        CreditEntry adjust = CreditEntry.adjust("c1", -6_500L, "o1", "void", T0);
        assertEquals("o1", adjust.getOrderId());
        assertEquals("o2", adjust.withOrderId("o2").getOrderId());
    }
}
