package com.h2ok.prannsss.app.ui.owner.customers;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.CLOCK;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.NOW;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.buyer;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.holding;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.CloseUtang;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.LinkBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

public class CustomerProfileViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private FakeStationRepository station;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository(CLOCK);
        station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
    }

    private CustomerProfileViewModel viewModel(String id) {
        return new CustomerProfileViewModel(
                new SavedStateHandle(Map.of(CustomerProfileViewModel.ARG_CUSTOMER_ID, id)),
                customers, station, network, CLOCK, new PaymentBuilder(CLOCK, new Random(7)),
                new AdjustmentBuilder(CLOCK), new ContainerBuilder(CLOCK), new CloseUtang(CLOCK),
                new LinkBuilder(CLOCK));
    }

    private static CustomerMessage message(LiveData<ConsumableEvent<CustomerMessage>> events) {
        ConsumableEvent<CustomerMessage> event = events.getValue();
        return event == null ? null : event.consume();
    }

    private Customer stored(String id) {
        return customers.getCustomer(id);
    }

    // ---- Content ----

    @Test
    public void showsTheCustomerAndTheStationDeposit() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 12_000L));

        CustomerProfileContent content = viewModel("c1").getContent().getValue().getData();

        assertEquals("Maria Dela Cruz", content.getCustomer().getName());
        assertEquals(15_000L, content.getDepositPerGallonCentavos());
        assertNull(content.getSamePerson());
    }

    @Test
    public void missingCustomerShowsAnError() {
        UiState<CustomerProfileContent> state = viewModel("nope").getContent().getValue();

        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NOT_FOUND, state.getError().getKind());
    }

    @Test
    public void closeButtonShowsOnlyAtZeroWithUtangOnAndNotClosed() {
        customers.putCustomer(walkIn("zero", "Zero", 0L));
        customers.putCustomer(walkIn("owes", "Owes", 100L));
        customers.putCustomer(walkIn("off", "Off", 0L).toBuilder().creditEnabled(false).build());
        customers.putCustomer(walkIn("done", "Done", 0L).toBuilder().utangClosedAt(NOW).build());

        assertTrue(viewModel("zero").getContent().getValue().getData().canCloseUtang());
        assertFalse(viewModel("owes").getContent().getValue().getData().canCloseUtang());
        assertFalse(viewModel("off").getContent().getValue().getData().canCloseUtang());
        assertFalse(viewModel("done").getContent().getValue().getData().canCloseUtang());
    }

    // ---- Payment ----

    @Test
    public void partialPaymentLowersTheBalanceAndWritesALedgerEntry() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        vm.recordPayment(10_000L, PaymentMethod.CASH);

        assertEquals(20_000L, stored("c1").getBalanceCentavos());
        List<CreditEntry> entries = customers.getCreditEntries("c1");
        assertEquals(1, entries.size());
        assertEquals(CreditEntryType.PAYMENT, entries.get(0).getType());
        assertEquals(-10_000L, entries.get(0).getAmountCentavos());
        assertEquals(PaymentMethod.CASH, entries.get(0).getPaymentMethod());
        assertEquals(CustomerMessage.PAYMENT_SAVED, message(vm.getMessages()));
        assertNotNull(vm.getSaved().getValue().consume());
        assertFalse(vm.getSaving().getValue());
    }

    @Test
    public void fullPaymentByGcashClearsTheBalanceAndOwingSince() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        vm.recordPayment(30_000L, PaymentMethod.GCASH);

        assertEquals(0L, stored("c1").getBalanceCentavos());
        assertNull(stored("c1").getOwingSince());
        CreditEntry entry = customers.getCreditEntries("c1").get(0);
        assertEquals(PaymentMethod.GCASH, entry.getPaymentMethod());
        assertNotNull(entry.getPaymentRef());
    }

    @Test
    public void paymentLargerThanTheBalanceIsRefusedAndNothingIsSaved() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        assertEquals(CustomerMessage.OVER_BALANCE, vm.checkPayment(30_001L, PaymentMethod.CASH));
        vm.recordPayment(30_001L, PaymentMethod.CASH);

        assertEquals(CustomerMessage.OVER_BALANCE, message(vm.getFormFailures()));
        assertEquals(30_000L, stored("c1").getBalanceCentavos());
        assertTrue(customers.getCreditEntries("c1").isEmpty());
        assertNull(vm.getSaved().getValue());
    }

    @Test
    public void paymentNeedsAnAmountAboveZeroAndSomethingOwed() {
        customers.putCustomer(walkIn("owes", "Owes", 5_000L));
        customers.putCustomer(walkIn("clear", "Clear", 0L));

        assertEquals(CustomerMessage.AMOUNT_NOT_POSITIVE,
                viewModel("owes").checkPayment(null, PaymentMethod.CASH));
        assertEquals(CustomerMessage.AMOUNT_NOT_POSITIVE,
                viewModel("owes").checkPayment(0L, PaymentMethod.CASH));
        assertEquals(CustomerMessage.NOTHING_OWED,
                viewModel("clear").checkPayment(100L, PaymentMethod.CASH));
        assertNull(viewModel("owes").checkPayment(5_000L, PaymentMethod.MAYA));
    }

    // ---- Adjust ----

    @Test
    public void forgivingLowersTheBalanceWithItsReason() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        vm.adjust(CreditAdjustReason.FORGIVEN, -5_000L, "");

        assertEquals(25_000L, stored("c1").getBalanceCentavos());
        CreditEntry entry = customers.getCreditEntries("c1").get(0);
        assertEquals(CreditEntryType.ADJUST, entry.getType());
        assertEquals(CreditAdjustReason.FORGIVEN, entry.getAdjustReason());
        assertEquals(-5_000L, entry.getAmountCentavos());
        assertEquals(CustomerMessage.ADJUSTMENT_SAVED, message(vm.getMessages()));
    }

    @Test
    public void raisingForACorrectionIsAllowed() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        vm.adjust(CreditAdjustReason.CORRECTION, 2_500L, "Missed one refill");

        assertEquals(32_500L, stored("c1").getBalanceCentavos());
        assertEquals("Missed one refill", customers.getCreditEntries("c1").get(0).getNote());
    }

    @Test
    public void reasonOtherNeedsANoteAndKeepsItCleaned() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        assertEquals(CustomerMessage.NOTE_REQUIRED,
                vm.checkAdjustment(CreditAdjustReason.OTHER, -100L, "   "));
        vm.adjust(CreditAdjustReason.OTHER, -100L, "  paid   with\n eggs ");

        assertEquals("paid with eggs", customers.getCreditEntries("c1").get(0).getNote());
    }

    @Test
    public void adjustNeedsAReasonAnAmountAndCannotGoBelowZero() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 1_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        assertEquals(CustomerMessage.REASON_REQUIRED, vm.checkAdjustment(null, -100L, ""));
        assertEquals(CustomerMessage.AMOUNT_ZERO,
                vm.checkAdjustment(CreditAdjustReason.CORRECTION, null, ""));
        assertEquals(CustomerMessage.AMOUNT_ZERO,
                vm.checkAdjustment(CreditAdjustReason.CORRECTION, 0L, ""));
        assertEquals(CustomerMessage.BELOW_ZERO,
                vm.checkAdjustment(CreditAdjustReason.FORGIVEN, -1_001L, ""));
        vm.adjust(null, -100L, "");
        assertEquals(CustomerMessage.REASON_REQUIRED, message(vm.getFormFailures()));
        assertEquals(1_000L, stored("c1").getBalanceCentavos());
    }

    // ---- Gallons ----

    @Test
    public void lendingAddsGallonsAndTheStationDepositPerGallon() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 0L));
        CustomerProfileViewModel vm = viewModel("c1");

        vm.lend(2);

        assertEquals(2, stored("c1").getGallonsHeld());
        assertEquals(30_000L, stored("c1").getDepositHeldCentavos());
        assertEquals(ContainerEntryType.LEND, customers.getContainerEntries("c1").get(0).getType());
        assertEquals(CustomerMessage.GALLONS_LENT, message(vm.getMessages()));
    }

    @Test
    public void lendingNeedsAtLeastOneGallonAndLoadedStationSettings() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 0L));

        assertEquals(CustomerMessage.QTY_NOT_POSITIVE, viewModel("c1").checkLend(0));
        FakeStationRepository empty = new FakeStationRepository();
        CustomerProfileViewModel noStation = new CustomerProfileViewModel(
                new SavedStateHandle(Map.of(CustomerProfileViewModel.ARG_CUSTOMER_ID, "c1")),
                customers, empty, network, CLOCK, new PaymentBuilder(CLOCK, new Random(7)),
                new AdjustmentBuilder(CLOCK), new ContainerBuilder(CLOCK), new CloseUtang(CLOCK),
                new LinkBuilder(CLOCK));
        assertEquals(CustomerMessage.STATION_UNAVAILABLE, noStation.checkLend(1));
        noStation.lend(1);
        assertEquals(CustomerMessage.STATION_UNAVAILABLE, message(noStation.getFormFailures()));
        assertEquals(0, stored("c1").getGallonsHeld());
    }

    @Test
    public void returningForCashBackKeepsTheBalanceAndRefundsTheDeposit() {
        customers.putCustomer(holding(walkIn("c1", "Maria Dela Cruz", 20_000L), 3, 45_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        vm.returnGallons(1, RefundMode.CASH_BACK);

        assertEquals(2, stored("c1").getGallonsHeld());
        assertEquals(30_000L, stored("c1").getDepositHeldCentavos());
        assertEquals(20_000L, stored("c1").getBalanceCentavos());
        assertEquals(ContainerEntryType.RETURN, customers.getContainerEntries("c1").get(0).getType());
        assertTrue(customers.getCreditEntries("c1").isEmpty());
        assertEquals(CustomerMessage.GALLONS_RETURNED, message(vm.getMessages()));
    }

    @Test
    public void returningOffUtangLowersTheBalanceAndPaysTheRestInCash() {
        customers.putCustomer(holding(walkIn("c1", "Maria Dela Cruz", 10_000L), 2, 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        CustomerChange preview = vm.previewReturn(1, RefundMode.OFF_UTANG);
        assertEquals(10_000L, -preview.getBalanceDeltaCentavos());
        assertEquals(5_000L, preview.getCashBackCentavos());
        vm.returnGallons(1, RefundMode.OFF_UTANG);

        assertEquals(0L, stored("c1").getBalanceCentavos());
        assertEquals(1, stored("c1").getGallonsHeld());
        assertEquals(15_000L, stored("c1").getDepositHeldCentavos());
        assertEquals(1, customers.getCreditEntries("c1").size());
        assertEquals(1, customers.getContainerEntries("c1").size());
    }

    @Test
    public void returningMoreThanHeldIsRefusedAndNothingIsSaved() {
        customers.putCustomer(holding(walkIn("c1", "Maria Dela Cruz", 0L), 1, 15_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        assertEquals(CustomerMessage.MORE_THAN_HELD, vm.checkReturn(2, RefundMode.CASH_BACK));
        assertNull(vm.previewReturn(2, RefundMode.CASH_BACK));
        vm.returnGallons(2, RefundMode.CASH_BACK);

        assertEquals(CustomerMessage.MORE_THAN_HELD, message(vm.getFormFailures()));
        assertEquals(1, stored("c1").getGallonsHeld());
        assertTrue(customers.getContainerEntries("c1").isEmpty());
    }

    // ---- Close utang ----

    @Test
    public void closingUtangWorksOnlyAtZero() {
        customers.putCustomer(walkIn("zero", "Zero", 0L));
        customers.putCustomer(walkIn("owes", "Owes", 100L));
        CustomerProfileViewModel zero = viewModel("zero");
        CustomerProfileViewModel owes = viewModel("owes");

        owes.closeUtang();
        zero.closeUtang();

        assertEquals(CustomerMessage.BALANCE_NOT_ZERO, message(owes.getMessages()));
        assertNull(stored("owes").getUtangClosedAt());
        assertEquals(CustomerMessage.UTANG_CLOSED, message(zero.getMessages()));
        assertNotNull(stored("zero").getUtangClosedAt());
    }

    // ---- Link ----

    @Test
    public void matchingWalkInAndBuyerOfferTheLinkOnBothProfiles() {
        customers.putCustomer(holding(walkIn("w", "Maria Dela Cruz", 12_000L), 1, 15_000L));
        customers.putCustomer(buyer("b", "maria  dela cruz", 0L));

        CustomerProfileContent walkIn = viewModel("w").getContent().getValue().getData();
        CustomerProfileContent buyer = viewModel("b").getContent().getValue().getData();

        assertEquals("b", walkIn.getSamePerson().getId());
        assertEquals("w", buyer.getSamePerson().getId());
    }

    @Test
    public void linkingMovesUtangDepositAndGallonsToTheAppAccount() {
        customers.putCustomer(holding(walkIn("w", "Maria Dela Cruz", 12_000L), 1, 15_000L));
        customers.putCustomer(buyer("b", "Maria Dela Cruz", 0L));
        CustomerProfileViewModel vm = viewModel("w");

        vm.link();

        assertEquals("b", stored("w").getLinkedInto());
        assertEquals(0L, stored("w").getBalanceCentavos());
        assertEquals(0, stored("w").getGallonsHeld());
        assertEquals(12_000L, stored("b").getBalanceCentavos());
        assertEquals(1, stored("b").getGallonsHeld());
        assertEquals(15_000L, stored("b").getDepositHeldCentavos());
        assertEquals(CustomerMessage.LINKED, message(vm.getMessages()));
        assertFalse(customers.getCreditEntries("b").isEmpty());
    }

    @Test
    public void linkingFromTheBuyerProfileDoesTheSame() {
        customers.putCustomer(walkIn("w", "Maria Dela Cruz", 12_000L));
        customers.putCustomer(buyer("b", "Maria Dela Cruz", 0L));

        viewModel("b").link();

        assertEquals("b", stored("w").getLinkedInto());
        assertEquals(12_000L, stored("b").getBalanceCentavos());
    }

    @Test
    public void linkingWithoutAMatchIsRefused() {
        customers.putCustomer(walkIn("w", "Maria Dela Cruz", 12_000L));
        customers.putCustomer(buyer("b", "Maria Santos", 0L));
        CustomerProfileViewModel vm = viewModel("w");

        assertNull(vm.getContent().getValue().getData().getSamePerson());
        vm.link();

        assertEquals(CustomerMessage.NOT_A_MATCH, message(vm.getMessages()));
        assertNull(stored("w").getLinkedInto());
    }

    // ---- Offline and failures ----

    @Test
    public void everyMoneyActionIsBlockedOffline() {
        customers.putCustomer(holding(walkIn("c1", "Maria Dela Cruz", 30_000L), 2, 30_000L));
        customers.putCustomer(walkIn("zero", "Zero", 0L));
        customers.putCustomer(buyer("b", "Zero", 0L));
        network.setOnline(false);
        CustomerProfileViewModel vm = viewModel("c1");

        vm.recordPayment(100L, PaymentMethod.CASH);
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(vm.getFormFailures()));
        vm.adjust(CreditAdjustReason.CORRECTION, 100L, "");
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(vm.getFormFailures()));
        vm.lend(1);
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(vm.getFormFailures()));
        vm.returnGallons(1, RefundMode.CASH_BACK);
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(vm.getFormFailures()));
        CustomerProfileViewModel zero = viewModel("zero");
        zero.closeUtang();
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(zero.getMessages()));
        zero.link();
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(zero.getMessages()));

        assertEquals(30_000L, stored("c1").getBalanceCentavos());
        assertEquals(2, stored("c1").getGallonsHeld());
        assertNull(stored("zero").getUtangClosedAt());
        assertTrue(customers.getCreditEntries("c1").isEmpty());
    }

    @Test
    public void failedSaveShowsTheNetworkOrGenericMessageAndStopsSaving() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 30_000L));
        CustomerProfileViewModel vm = viewModel("c1");

        customers.setFailure(AppError.of(AppError.Kind.NETWORK, "down"));
        vm.recordPayment(100L, PaymentMethod.CASH);
        assertEquals(CustomerMessage.NEEDS_INTERNET, message(vm.getFormFailures()));
        assertFalse(vm.getSaving().getValue());

        customers.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        vm.recordPayment(100L, PaymentMethod.CASH);
        assertEquals(CustomerMessage.SAVE_FAILED, message(vm.getFormFailures()));
        assertNull(vm.getSaved().getValue());
    }
}
