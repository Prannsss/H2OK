package com.h2ok.prannsss.app.ui.buyer.credit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;

/** The Utang and Gallons cards on the buyer Profile: what they show and when they hide. */
public class BuyerCreditViewModelTest {

    private static final String UID = "buyer1";
    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeCustomerRepository customers;
    private BuyerCreditViewModel viewModel;
    private BuyerCreditSummary shown;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        customers = new FakeCustomerRepository();
        viewModel = new BuyerCreditViewModel(auth, customers);
        Observer<BuyerCreditSummary> observer = summary -> shown = summary;
        viewModel.getSummary().observeForever(observer);
    }

    private Customer.Builder buyer() {
        return Customer.builder().id(UID).uid(UID).name("Maria Santos").createdAt(NOW);
    }

    @Test
    public void utangShowsOwedLimitAndPercent() {
        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L)
                .balanceCentavos(20_000L).build());

        assertNotNull(shown);
        assertTrue(shown.isUtangVisible());
        assertEquals(20_000L, shown.getOwedCentavos());
        assertEquals(50_000L, shown.getLimitCentavos());
        assertEquals(40, shown.getPercentUsed());
        assertEquals(CreditStatus.OK, shown.getStatus());
    }

    @Test
    public void nearTheLimitIsFlagged() {
        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L)
                .balanceCentavos(40_000L).build());

        assertEquals(CreditStatus.NEAR, shown.getStatus());
        assertEquals(80, shown.getPercentUsed());
    }

    @Test
    public void atTheLimitIsFlagged() {
        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L)
                .balanceCentavos(50_000L).build());

        assertEquals(CreditStatus.LIMIT, shown.getStatus());
        assertEquals(100, shown.getPercentUsed());
    }

    @Test
    public void utangCardIsHiddenWhenCreditIsOffAndNothingIsOwed() {
        customers.putCustomer(buyer().creditEnabled(false).balanceCentavos(0L).build());

        assertFalse(shown.isUtangVisible());
    }

    @Test
    public void utangCardStaysWhenCreditIsOffButSomethingIsStillOwed() {
        customers.putCustomer(buyer().creditEnabled(false).balanceCentavos(7_500L).build());

        assertTrue(shown.isUtangVisible());
        assertEquals(7_500L, shown.getOwedCentavos());
        assertEquals(CreditStatus.OFF, shown.getStatus());
    }

    @Test
    public void utangCardShowsWithCreditOnAndNothingOwed() {
        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L).build());

        assertTrue(shown.isUtangVisible());
        assertEquals(0L, shown.getOwedCentavos());
        assertEquals(0, shown.getPercentUsed());
    }

    @Test
    public void gallonsCardShowsHeldGallonsAndDeposit() {
        customers.putCustomer(buyer().gallonsHeld(2).depositHeldCentavos(30_000L).build());

        assertTrue(shown.isGallonsVisible());
        assertEquals(2, shown.getGallonsHeld());
        assertEquals(30_000L, shown.getDepositHeldCentavos());
    }

    @Test
    public void gallonsCardIsHiddenWhenNothingIsHeld() {
        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L).build());

        assertFalse(shown.isGallonsVisible());
    }

    @Test
    public void bothCardsHideWhenTheStationHasNoRecordOfTheBuyer() {
        customers.putCustomer(Customer.builder().id("someoneElse").name("Pedro").createdAt(NOW).build());

        assertNull(shown);
    }

    @Test
    public void aSignedOutBuyerSeesNothing() {
        BuyerCreditViewModel signedOut = new BuyerCreditViewModel(new FakeAuthRepository(), customers);
        BuyerCreditSummary[] seen = new BuyerCreditSummary[1];
        signedOut.getSummary().observeForever(summary -> seen[0] = summary);

        assertNull(seen[0]);
    }

    @Test
    public void changesAtTheStationUpdateTheCards() {
        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L).build());
        assertEquals(0L, shown.getOwedCentavos());

        customers.putCustomer(buyer().creditEnabled(true).creditLimitCentavos(50_000L)
                .balanceCentavos(12_000L).build());

        assertEquals(12_000L, shown.getOwedCentavos());
    }
}
