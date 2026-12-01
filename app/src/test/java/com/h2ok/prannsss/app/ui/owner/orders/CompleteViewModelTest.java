package com.h2ok.prannsss.app.ui.owner.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CompleteViewModelTest {

    private static final String ID = "o1";
    private static final String CUSTOMER = AppOrderFixtures.BUYER_UID;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeCustomerRepository customers;
    private FakeInventoryRepository inventory;
    private FakeCatalogRepository catalog;
    private FakeNetworkStatus network;
    private CompleteViewModel viewModel;
    private UiState<CompleteState> latest;
    private final List<OrderNotice> outcomes = new ArrayList<>();

    @Before
    public void setUp() {
        Clock clock = Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC);
        orders = new FakeOrderRepository(clock);
        customers = new FakeCustomerRepository();
        inventory = new FakeInventoryRepository();
        inventory.seedItems();
        orders.link(inventory, customers);
        catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        network = new FakeNetworkStatus();
        customers.putCustomer(OrderScreenFixtures.customer(0L));
    }

    private void open(Order order) {
        orders.putOrder(order);
        Clock clock = Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC);
        OwnerOrderActions actions = new OwnerOrderActions(orders, network,
                new CompletionBuilder(new StockCalculator(), clock));
        viewModel = new CompleteViewModel(new SavedStateHandle(Map.of(
                OrderFormViewModel.ARG_ORDER_ID, ID)), orders, catalog, customers, actions);
        viewModel.getState().observeForever(state -> latest = state);
        viewModel.getOutcomes().observeForever(event -> {
            OrderNotice notice = event.consume();
            if (notice != null) {
                outcomes.add(notice);
            }
        });
    }

    private CompleteState state() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    private static Order handover(PaymentMethod method) {
        Order base = OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY, method,
                OrderScreenFixtures.NOW.minusSeconds(600));
        return OrderScreenFixtures.in(base, OrderStatus.OUT_FOR_DELIVERY);
    }

    @Test
    public void cashOrderOffersTheExactAmountChipsAndNoChangeYet() {
        open(handover(PaymentMethod.CASH));

        CompleteState state = state();

        assertEquals(CompleteState.Mode.CASH, state.getMode());
        assertEquals(state.getTotalCentavos(), state.getQuickAmounts().get(0).longValue());
        assertTrue(state.canComplete());
        assertNull(state.getCashCentavos());
        assertFalse(state.isUtangOrder());
    }

    @Test
    public void cashCollectedWithoutAnAmountCompletesAndMarksPaid() {
        open(handover(PaymentMethod.CASH));

        viewModel.complete();

        Order stored = orders.getOrder(ID);
        assertEquals(OrderStatus.COMPLETED, stored.getStatus());
        assertEquals(PaymentStatus.PAID, stored.getPaymentStatus());
        assertNull(stored.getCashReceivedCentavos());
        assertEquals(OrderNotice.Kind.COMPLETED, outcomes.get(0).getKind());
    }

    @Test
    public void cashReceivedShowsChangeAndIsSaved() {
        open(handover(PaymentMethod.CASH));
        long total = state().getTotalCentavos();

        viewModel.setCashText("1000");

        assertEquals(100_000L - total, state().getChangeCentavos());
        assertTrue(state().canComplete());
        viewModel.complete();
        Order stored = orders.getOrder(ID);
        assertEquals(Long.valueOf(100_000L), stored.getCashReceivedCentavos());
        assertEquals(Long.valueOf(100_000L - total), stored.getChangeCentavos());
        assertEquals(PaymentStatus.PAID, stored.getPaymentStatus());
    }

    @Test
    public void quickChipFillsTheCash() {
        open(handover(PaymentMethod.CASH));
        long chip = state().getQuickAmounts().get(state().getQuickAmounts().size() - 1);

        viewModel.selectQuickAmount(chip);

        assertEquals(Long.valueOf(chip), state().getCashCentavos());
        assertTrue(state().canComplete());
    }

    @Test
    public void cashBelowTheTotalBlocksCompleting() {
        open(handover(PaymentMethod.CASH));
        long total = state().getTotalCentavos();

        viewModel.setCashText("1");

        assertEquals(total - 100L, state().getShortfallCentavos());
        assertFalse(state().canComplete());
        viewModel.complete();
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, orders.getOrder(ID).getStatus());
        assertTrue(outcomes.isEmpty());
    }

    @Test
    public void notANumberBlocksCompleting() {
        open(handover(PaymentMethod.CASH));

        viewModel.setCashText("abc");

        assertNull(state().getCashCentavos());
        assertFalse(state().canComplete());
    }

    @Test
    public void completingDeductsStockAndCountsTheOrder() {
        open(handover(PaymentMethod.CASH));

        viewModel.complete();

        assertFalse(orders.getSavedMovements().isEmpty());
        assertEquals(1, customers.getCustomer(CUSTOMER).getOrderCount());
    }

    @Test
    public void utangOrderWithinTheLimitIsChargedToTheCustomer() {
        open(handover(PaymentMethod.UTANG));
        CompleteState state = state();

        assertEquals(CompleteState.Mode.UTANG, state.getMode());
        assertTrue(state.getCreditCheck().isAllowed());
        assertFalse(state.isBlockedByCredit());
        assertTrue(state.canComplete());

        viewModel.complete();

        Order stored = orders.getOrder(ID);
        assertEquals(PaymentStatus.ON_CREDIT, stored.getPaymentStatus());
        assertEquals(state.getTotalCentavos(), customers.getCustomer(CUSTOMER).getBalanceCentavos());
        assertEquals(CreditEntryType.CHARGE, orders.getSavedCreditEntries().get(0).getType());
    }

    @Test
    public void utangOrderOverTheLimitIsBlocked() {
        customers.putCustomer(OrderScreenFixtures.customer(50_000L));
        open(handover(PaymentMethod.UTANG));

        CompleteState state = state();

        assertTrue(state.isBlockedByCredit());
        assertFalse(state.canComplete());
        assertTrue(state.getCreditCheck().getOverLimitByCentavos() > 0L);
        viewModel.complete();
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, orders.getOrder(ID).getStatus());
        assertTrue(orders.getSavedCreditEntries().isEmpty());
    }

    @Test
    public void creditTurnedOffBlocksUtang() {
        customers.putCustomer(com.h2ok.prannsss.app.domain.model.Customer.of(CUSTOMER, "Maria Santos",
                null, false, 0L, 0L, 0L, 0, OrderScreenFixtures.NOW));
        open(handover(PaymentMethod.UTANG));

        assertTrue(state().isBlockedByCredit());
        assertFalse(state().canComplete());
    }

    @Test
    public void blockedUtangOrderCanBeCollectedInCashInstead() {
        customers.putCustomer(OrderScreenFixtures.customer(50_000L));
        open(handover(PaymentMethod.UTANG));

        viewModel.collectCashInstead();

        CompleteState state = state();
        assertEquals(CompleteState.Mode.CASH, state.getMode());
        assertTrue(state.isSwitchedToCash());
        assertTrue(state.canComplete());
        assertTrue(viewModel.isDirty());
        viewModel.complete();
        Order stored = orders.getOrder(ID);
        assertEquals(PaymentMethod.CASH, stored.getPaymentMethod());
        assertEquals(PaymentStatus.PAID, stored.getPaymentStatus());
        assertEquals(50_000L, customers.getCustomer(CUSTOMER).getBalanceCentavos());
    }

    @Test
    public void switchingBackToUtangClearsTheCash() {
        open(handover(PaymentMethod.UTANG));
        viewModel.collectCashInstead();
        viewModel.setCashText("500");

        viewModel.chargeToUtangInstead();

        assertEquals(CompleteState.Mode.UTANG, state().getMode());
        assertEquals("", state().getCashText());
        assertFalse(viewModel.isDirty());
    }

    @Test
    public void demoOrderIsAlreadyPaid() {
        open(handover(PaymentMethod.GCASH));

        CompleteState state = state();

        assertEquals(CompleteState.Mode.ALREADY_PAID, state.getMode());
        assertTrue(state.canComplete());
        viewModel.complete();
        Order stored = orders.getOrder(ID);
        assertEquals(OrderStatus.COMPLETED, stored.getStatus());
        assertEquals(PaymentMethod.GCASH, stored.getPaymentMethod());
        assertEquals(PaymentStatus.PAID, stored.getPaymentStatus());
        assertNull(stored.getCashReceivedCentavos());
    }

    @Test
    public void offlineBlocksCompleting() {
        open(handover(PaymentMethod.CASH));
        network.setOnline(false);

        viewModel.complete();

        assertEquals(OrderStatus.OUT_FOR_DELIVERY, orders.getOrder(ID).getStatus());
        assertEquals(OrderNotice.Kind.NEEDS_INTERNET, outcomes.get(0).getKind());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void staleOrderShowsTheChangedMessage() {
        open(handover(PaymentMethod.CASH));
        orders.setFailure(AppError.of(AppError.Kind.INVALID_INPUT, "stale"));

        viewModel.complete();

        assertEquals(OrderNotice.Kind.STALE, outcomes.get(0).getKind());
    }

    @Test
    public void refusedUtangWriteMeansTheCreditChanged() {
        open(handover(PaymentMethod.UTANG));
        orders.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "limit"));

        viewModel.complete();

        assertEquals(OrderNotice.Kind.CREDIT_REFUSED, outcomes.get(0).getKind());
    }

    @Test
    public void orderNotAtTheHandoverCannotBeCompleted() {
        open(OrderScreenFixtures.in(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY),
                OrderStatus.PREPARING));

        assertFalse(state().canComplete());
    }

    @Test
    public void typingCashMakesTheSheetDirty() {
        open(handover(PaymentMethod.CASH));
        assertFalse(viewModel.isDirty());

        viewModel.setCashText("200");

        assertTrue(viewModel.isDirty());
    }

    @Test
    public void missingCustomerIsAnError() {
        orders.putOrder(handover(PaymentMethod.CASH));
        FakeCustomerRepository empty = new FakeCustomerRepository();
        OwnerOrderActions actions = new OwnerOrderActions(orders, network, new CompletionBuilder(
                new StockCalculator(), Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        viewModel = new CompleteViewModel(new SavedStateHandle(Map.of(
                OrderFormViewModel.ARG_ORDER_ID, ID)), orders, catalog, empty, actions);
        viewModel.getState().observeForever(state -> latest = state);

        assertEquals(UiState.Status.ERROR, latest.getStatus());
    }

    @Test
    public void needsAnOrderId() {
        OwnerOrderActions actions = new OwnerOrderActions(orders, network, new CompletionBuilder(
                new StockCalculator(), Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        assertThrows(IllegalArgumentException.class, () -> new CompleteViewModel(new SavedStateHandle(),
                orders, catalog, customers, actions));
    }

    @Test
    public void cashTypedWithCommasIsParsed() {
        open(handover(PaymentMethod.CASH));

        viewModel.setCashText("1,250.50");

        assertEquals(Long.valueOf(125_050L), state().getCashCentavos());
        assertTrue(state().canComplete());
    }
}
