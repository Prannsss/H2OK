package com.h2ok.prannsss.app.ui.owner.sales;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;

public class SaleReceiptViewModelTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:00:00Z");
    private static final String ORDER_ID = "o1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeStationRepository station;
    private FakeInventoryRepository inventory;
    private FakeCustomerRepository customers;
    private UiState<ReceiptModel> latest;
    private final Observer<UiState<ReceiptModel>> observer = state -> latest = state;

    @Before
    public void setUp() {
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        station = new FakeStationRepository();
        inventory = new FakeInventoryRepository();
        inventory.seedItems();
        customers = new FakeCustomerRepository();
        orders.link(inventory, customers);
        station.setSettings(SalesFixtures.station());
    }

    private SaleReceiptViewModel open(boolean fromCounter) {
        SaleReceiptViewModel viewModel = new SaleReceiptViewModel(new SavedStateHandle(Map.of(
                SaleReceiptViewModel.ARG_ORDER_ID, ORDER_ID,
                SaleReceiptViewModel.ARG_FROM_COUNTER, fromCounter)), orders, station);
        viewModel.getReceipt().observeForever(observer);
        return viewModel;
    }

    private void put(Order order) {
        orders.putOrder(order);
    }

    private ReceiptModel model() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    @Test
    public void cashReceiptHasStationNumberAndChange() {
        put(SalesFixtures.cashSale(ORDER_ID, 42, NOW));

        open(true);

        ReceiptModel model = model();
        assertEquals("H2OK", model.getStationName());
        assertEquals("+63 995 395 2134", model.getStationPhone());
        assertEquals("WR-0042", model.getNumberText());
        assertEquals(Long.valueOf(3_500L), model.getChangeCentavos());
    }

    @Test
    public void gcashReceiptIsDemoWithReference() {
        put(SalesFixtures.gcashSale(ORDER_ID, 3, NOW));

        open(false);

        assertTrue(model().isDemoPayment());
        assertEquals("GC-DEMO-4F7K2Q", model().getPaymentRef());
    }

    @Test
    public void utangReceiptNamesTheCustomer() {
        put(SalesFixtures.utangSale(ORDER_ID, 4, NOW, "c1", "Aling Nena"));

        open(false);

        assertEquals(PaymentMethod.UTANG, model().getPaymentMethod());
        assertEquals("Aling Nena", model().getCustomerName());
    }

    @Test
    public void offlineReceiptShowsNumberPending() {
        put(SalesFixtures.pendingSale(ORDER_ID, NOW));

        open(true);

        assertTrue(model().isNumberPending());
    }

    @Test
    public void missingOrderIsAnError() {
        open(false);

        assertEquals(UiState.Status.ERROR, latest.getStatus());
        assertEquals(AppError.Kind.NOT_FOUND, latest.getError().getKind());
    }

    @Test
    public void retryLoadsAgain() {
        SaleReceiptViewModel viewModel = open(false);
        assertEquals(UiState.Status.ERROR, latest.getStatus());

        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        viewModel.retry();

        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
    }

    @Test
    public void receiptNeedsAnOrderId() {
        assertThrows(IllegalArgumentException.class, () -> new SaleReceiptViewModel(
                new SavedStateHandle(), orders, station));
    }

    @Test
    public void fromCounterDefaultsToFalse() {
        SaleReceiptViewModel viewModel = new SaleReceiptViewModel(
                new SavedStateHandle(Map.of(SaleReceiptViewModel.ARG_ORDER_ID, ORDER_ID)),
                orders, station);

        assertFalse(viewModel.isFromCounter());
        assertTrue(open(true).isFromCounter());
    }

    @Test
    public void voidNeedsAReason() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);

        Set<VoidInputError> errors = viewModel.voidSale(null, "");

        assertEquals(Set.of(VoidInputError.REASON_REQUIRED), errors);
        assertEquals(OrderStatus.COMPLETED, orders.getOrder(ORDER_ID).getStatus());
    }

    @Test
    public void otherNeedsANote() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);

        assertEquals(Set.of(VoidInputError.NOTE_REQUIRED),
                viewModel.voidSale(VoidReason.OTHER, "   "));
        assertEquals(Set.of(VoidInputError.NOTE_REQUIRED),
                viewModel.voidSale(VoidReason.OTHER, null));
        assertEquals(OrderStatus.COMPLETED, orders.getOrder(ORDER_ID).getStatus());
    }

    @Test
    public void noteCannotBeTooLong() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);
        String tooLong = "x".repeat(SaleReceiptViewModel.MAX_NOTE_LENGTH + 1);

        assertEquals(Set.of(VoidInputError.NOTE_TOO_LONG),
                viewModel.voidSale(VoidReason.WRONG_ITEM, tooLong));
    }

    @Test
    public void validReasonWithoutNoteVoidsTheSale() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);

        Set<VoidInputError> errors = viewModel.voidSale(VoidReason.WRONG_ITEM, "");

        assertTrue(errors.isEmpty());
        Order stored = orders.getOrder(ORDER_ID);
        assertEquals(OrderStatus.VOIDED, stored.getStatus());
        assertEquals(VoidReason.WRONG_ITEM, stored.getVoidReason());
        assertTrue(model().isVoided());
        assertFalse(model().isVoidable());
        assertNotNull(viewModel.getVoidSaved().getValue().consume());
        assertEquals(SalesMessage.SALE_VOIDED, viewModel.getMessages().getValue().consume());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void otherWithANoteIsKeptTrimmed() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);

        assertTrue(viewModel.voidSale(VoidReason.OTHER, "  Wrong customer  ").isEmpty());

        assertEquals("Wrong customer", orders.getOrder(ORDER_ID).getVoidNote());
        assertEquals("Wrong customer", model().getVoidNote());
    }

    @Test
    public void voidPutsStockBack() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);
        long before = inventory.observeItems().getValue().getValue().stream()
                .filter(i -> i.getId().equals("caps")).findFirst().orElseThrow()
                .getOnHand().getMilli();

        viewModel.voidSale(VoidReason.CUSTOMER_RETURNED, null);

        long after = inventory.observeItems().getValue().getValue().stream()
                .filter(i -> i.getId().equals("caps")).findFirst().orElseThrow()
                .getOnHand().getMilli();
        assertEquals(before + 1_000L, after);
    }

    @Test
    public void voidTakesTheUtangBackOff() {
        customers.putCustomer(Customer.of("c1", "Aling Nena", PhoneNumber.parse("09171234567"),
                true, 50_000L, 6_500L, 6_500L, 1, NOW));
        put(SalesFixtures.utangSale(ORDER_ID, 1, NOW, "c1", "Aling Nena"));
        SaleReceiptViewModel viewModel = open(false);

        viewModel.voidSale(VoidReason.WRONG_AMOUNT, null);

        assertEquals(0L, customers.getCustomer("c1").getBalanceCentavos());
    }

    @Test
    public void failedVoidKeepsTheSaleAndReportsIt() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);
        orders.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        Set<VoidInputError> errors = viewModel.voidSale(VoidReason.WRONG_ITEM, null);

        assertTrue(errors.isEmpty());
        assertEquals(OrderStatus.COMPLETED, orders.getOrder(ORDER_ID).getStatus());
        assertEquals(SalesMessage.VOID_FAILED, viewModel.getVoidFailures().getValue().consume());
        assertNull(viewModel.getVoidSaved().getValue());
        assertFalse(viewModel.getSaving().getValue());
        assertTrue(model().isVoidable());
    }

    @Test
    public void onlyCompletedSalesCanBeVoided() {
        put(SalesFixtures.voided(SalesFixtures.cashSale(ORDER_ID, 1, NOW),
                VoidReason.WRONG_ITEM, null));
        SaleReceiptViewModel viewModel = open(false);

        Set<VoidInputError> errors = viewModel.voidSale(VoidReason.WRONG_ITEM, null);

        assertTrue(errors.contains(VoidInputError.NOT_VOIDABLE));
        assertTrue(orders.getSavedMovements().isEmpty());
        assertFalse(model().isVoidable());
    }

    @Test
    public void cannotVoidBeforeTheOrderLoaded() {
        SaleReceiptViewModel viewModel = open(false);

        assertTrue(viewModel.validateVoid(VoidReason.WRONG_ITEM, null)
                .contains(VoidInputError.NOT_VOIDABLE));
    }

    @Test
    public void voidNoteSpacingIsCleaned() {
        put(SalesFixtures.cashSale(ORDER_ID, 1, NOW));
        SaleReceiptViewModel viewModel = open(false);

        assertTrue(viewModel.voidSale(VoidReason.OTHER, "  Wrong   customer \n charged ").isEmpty());

        assertEquals("Wrong customer charged", orders.getOrder(ORDER_ID).getVoidNote());
    }
}
