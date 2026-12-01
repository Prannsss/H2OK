package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import org.junit.Test;

import java.util.Random;

public class PaymentBuilderTest {

    private final PaymentBuilder builder = new PaymentBuilder(CustomerFixtures.CLOCK, new Random(7));

    private static Customer owing(long balance) {
        return CustomerFixtures.walkIn("c1", "Ana Reyes", balance);
    }

    @Test
    public void partialCashPaymentOf100OnA300BalanceLeaves200() {
        CustomerChange change = builder.build(owing(30_000L), 10_000L, PaymentMethod.CASH);
        assertEquals(20_000L, change.getAfter().getBalanceCentavos());
        assertEquals(-10_000L, change.getBalanceDeltaCentavos());
        assertEquals(1, change.getCreditEntries().size());
        CreditEntry entry = change.getCreditEntries().get(0);
        assertEquals(CreditEntryType.PAYMENT, entry.getType());
        assertEquals(-10_000L, entry.getAmountCentavos());
        assertEquals(PaymentMethod.CASH, entry.getPaymentMethod());
        assertNull(entry.getPaymentRef());
        assertEquals("c1", entry.getCustomerId());
        assertEquals(CustomerFixtures.NOW, entry.getAt());
        assertTrue(change.getContainerEntries().isEmpty());
    }

    @Test
    public void partialPaymentKeepsOwingSince() {
        CustomerChange change = builder.build(owing(30_000L), 10_000L, PaymentMethod.CASH);
        assertEquals(CustomerFixtures.EARLIER, change.getAfter().getOwingSince());
    }

    @Test
    public void fullPaymentClearsTheBalanceAndOwingSince() {
        CustomerChange change = builder.build(owing(30_000L), 30_000L, PaymentMethod.CASH);
        assertEquals(0L, change.getAfter().getBalanceCentavos());
        assertNull(change.getAfter().getOwingSince());
    }

    @Test
    public void eWalletPaymentGetsADemoReference() {
        CustomerChange gcash = builder.build(owing(30_000L), 5_000L, PaymentMethod.GCASH);
        CreditEntry entry = gcash.getCreditEntries().get(0);
        assertEquals(PaymentMethod.GCASH, entry.getPaymentMethod());
        assertTrue(entry.getPaymentRef().matches("GC-DEMO-[A-Z0-9]{6}"));
        CustomerChange maya = builder.build(owing(30_000L), 5_000L, PaymentMethod.MAYA);
        assertTrue(maya.getCreditEntries().get(0).getPaymentRef().matches("MY-DEMO-[A-Z0-9]{6}"));
    }

    @Test
    public void paymentLargerThanTheBalanceIsRefused() {
        CustomerChangeException e = assertThrows(CustomerChangeException.class,
                () -> builder.build(owing(30_000L), 30_001L, PaymentMethod.CASH));
        assertEquals(CustomerChangeException.Problem.OVER_BALANCE, e.getProblem());
    }

    @Test
    public void paymentOnACustomerWhoOwesNothingIsRefused() {
        CustomerChangeException e = assertThrows(CustomerChangeException.class,
                () -> builder.build(owing(0L), 100L, PaymentMethod.CASH));
        assertEquals(CustomerChangeException.Problem.NOTHING_OWED, e.getProblem());
    }

    @Test
    public void zeroOrNegativePaymentIsRefused() {
        assertEquals(CustomerChangeException.Problem.AMOUNT_NOT_POSITIVE, assertThrows(
                CustomerChangeException.class, () -> builder.build(owing(30_000L), 0L, PaymentMethod.CASH))
                .getProblem());
        assertEquals(CustomerChangeException.Problem.AMOUNT_NOT_POSITIVE, assertThrows(
                CustomerChangeException.class, () -> builder.build(owing(30_000L), -5L, PaymentMethod.CASH))
                .getProblem());
    }

    @Test
    public void utangIsNotAWayToPay() {
        assertThrows(IllegalArgumentException.class,
                () -> builder.build(owing(30_000L), 100L, PaymentMethod.UTANG));
    }

    @Test
    public void beforeIsTheCustomerAsRead() {
        Customer customer = owing(30_000L);
        assertEquals(customer, builder.build(customer, 100L, PaymentMethod.CASH).getBefore());
    }
}
