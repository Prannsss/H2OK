package com.h2ok.prannsss.app.domain.customer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Test;

public class ContainerBuilderTest {

    private static final long DEPOSIT = CustomerFixtures.DEPOSIT;

    private final ContainerBuilder builder = new ContainerBuilder(CustomerFixtures.CLOCK);

    private static Customer customer(long balance, int gallons) {
        return CustomerFixtures.withGallons(CustomerFixtures.walkIn("c1", "Ana Reyes", balance), gallons,
                gallons * DEPOSIT);
    }

    private static CustomerChangeException.Problem problemOf(Runnable action) {
        return assertThrows(CustomerChangeException.class, action::run).getProblem();
    }

    @Test
    public void lendingTwoGallonsChargesTheDepositAndAddsGallons() {
        CustomerChange change = builder.lend(customer(0L, 0), 2, DEPOSIT);
        assertEquals(2, change.getAfter().getGallonsHeld());
        assertEquals(30_000L, change.getAfter().getDepositHeldCentavos());
        assertEquals(2, change.getGallonsDelta());
        assertEquals(30_000L, change.getDepositDeltaCentavos());
        ContainerEntry entry = change.getContainerEntries().get(0);
        assertEquals(ContainerEntryType.LEND, entry.getType());
        assertEquals(2, entry.getQty());
        assertEquals(30_000L, entry.getDepositCentavos());
        assertEquals(CustomerFixtures.NOW, entry.getAt());
        assertTrue(change.getCreditEntries().isEmpty());
        assertEquals(0L, change.getBalanceDeltaCentavos());
    }

    @Test
    public void lendingAddsToWhatIsAlreadyHeld() {
        CustomerChange change = builder.lend(customer(0L, 1), 3, DEPOSIT);
        assertEquals(4, change.getAfter().getGallonsHeld());
        assertEquals(60_000L, change.getAfter().getDepositHeldCentavos());
    }

    @Test
    public void lendingZeroGallonsIsRefused() {
        assertEquals(CustomerChangeException.Problem.QTY_NOT_POSITIVE,
                problemOf(() -> builder.lend(customer(0L, 0), 0, DEPOSIT)));
    }

    @Test
    public void returningOneOfTwoRefundsOneDepositInCash() {
        CustomerChange change = builder.returnGallons(customer(0L, 2), 1, RefundMode.CASH_BACK);
        assertEquals(1, change.getAfter().getGallonsHeld());
        assertEquals(DEPOSIT, change.getAfter().getDepositHeldCentavos());
        assertEquals(-1, change.getGallonsDelta());
        assertEquals(DEPOSIT, change.getCashBackCentavos());
        ContainerEntry entry = change.getContainerEntries().get(0);
        assertEquals(ContainerEntryType.RETURN, entry.getType());
        assertEquals(1, entry.getQty());
        assertEquals(DEPOSIT, entry.getDepositCentavos());
        assertTrue(change.getCreditEntries().isEmpty());
    }

    @Test
    public void returningEverythingRefundsTheWholeDeposit() {
        Customer odd = CustomerFixtures.withGallons(CustomerFixtures.walkIn("c1", "Ana Reyes", 0L), 3, 44_999L);
        CustomerChange change = builder.returnGallons(odd, 3, RefundMode.CASH_BACK);
        assertEquals(0, change.getAfter().getGallonsHeld());
        assertEquals(0L, change.getAfter().getDepositHeldCentavos());
        assertEquals(44_999L, change.getCashBackCentavos());
    }

    @Test
    public void returningMoreThanHeldIsRefused() {
        assertEquals(CustomerChangeException.Problem.MORE_THAN_HELD,
                problemOf(() -> builder.returnGallons(customer(0L, 2), 3, RefundMode.CASH_BACK)));
        assertEquals(CustomerChangeException.Problem.MORE_THAN_HELD,
                problemOf(() -> builder.returnGallons(customer(0L, 0), 1, RefundMode.OFF_UTANG)));
    }

    @Test
    public void returningZeroIsRefused() {
        assertEquals(CustomerChangeException.Problem.QTY_NOT_POSITIVE,
                problemOf(() -> builder.returnGallons(customer(0L, 2), 0, RefundMode.CASH_BACK)));
    }

    @Test
    public void cashBackLeavesTheBalanceAlone() {
        CustomerChange change = builder.returnGallons(customer(20_000L, 2), 1, RefundMode.CASH_BACK);
        assertEquals(20_000L, change.getAfter().getBalanceCentavos());
        assertEquals(0L, change.getBalanceDeltaCentavos());
    }

    @Test
    public void offUtangTakesTheRefundOffTheBalance() {
        CustomerChange change = builder.returnGallons(customer(20_000L, 2), 1, RefundMode.OFF_UTANG);
        assertEquals(5_000L, change.getAfter().getBalanceCentavos());
        assertEquals(0L, change.getCashBackCentavos());
        CreditEntry entry = change.getCreditEntries().get(0);
        assertEquals(CreditEntryType.PAYMENT, entry.getType());
        assertEquals(-DEPOSIT, entry.getAmountCentavos());
        assertNull(entry.getPaymentMethod());
        assertEquals(CustomerFixtures.EARLIER, change.getAfter().getOwingSince());
    }

    @Test
    public void offUtangIsCappedAtTheBalanceAndTheRestIsCash() {
        CustomerChange change = builder.returnGallons(customer(4_000L, 2), 2, RefundMode.OFF_UTANG);
        assertEquals(0L, change.getAfter().getBalanceCentavos());
        assertNull(change.getAfter().getOwingSince());
        assertEquals(-4_000L, change.getCreditEntries().get(0).getAmountCentavos());
        assertEquals(26_000L, change.getCashBackCentavos());
        assertEquals(30_000L, change.getContainerEntries().get(0).getDepositCentavos());
    }

    @Test
    public void offUtangWithNothingOwedIsAllCash() {
        CustomerChange change = builder.returnGallons(customer(0L, 1), 1, RefundMode.OFF_UTANG);
        assertTrue(change.getCreditEntries().isEmpty());
        assertEquals(DEPOSIT, change.getCashBackCentavos());
        assertEquals(0L, change.getAfter().getBalanceCentavos());
    }

    @Test
    public void refundIsSharedEvenlyWhenTheDepositIsNotRoundPerGallon() {
        Customer c = CustomerFixtures.withGallons(CustomerFixtures.walkIn("c1", "Ana Reyes", 0L), 2, 30_001L);
        CustomerChange change = builder.returnGallons(c, 1, RefundMode.CASH_BACK);
        assertEquals(15_000L, change.getCashBackCentavos());
        assertEquals(15_001L, change.getAfter().getDepositHeldCentavos());
    }
}
