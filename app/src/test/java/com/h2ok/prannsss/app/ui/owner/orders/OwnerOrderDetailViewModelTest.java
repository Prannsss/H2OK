package com.h2ok.prannsss.app.ui.owner.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class OwnerOrderDetailViewModelTest {

    private static final String ID = "o1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeCustomerRepository customers;
    private FakeNetworkStatus network;
    private OwnerOrderDetailViewModel viewModel;
    private UiState<OrderDetail> latest;
    private final List<OrderEvent> events = new ArrayList<>();

    @Before
    public void setUp() {
        Clock clock = Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC);
        orders = new FakeOrderRepository(clock);
        customers = new FakeCustomerRepository();
        network = new FakeNetworkStatus();
        customers.putCustomer(OrderScreenFixtures.customer(0L));
    }

    private void open(Order order) {
        orders.putOrder(order);
        OwnerOrderActions actions = new OwnerOrderActions(orders, network,
                new CompletionBuilder(new StockCalculator(),
                        Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        viewModel = new OwnerOrderDetailViewModel(new SavedStateHandle(Map.of(
                OwnerOrderDetailViewModel.ARG_ORDER_ID, ID)), orders, customers, actions);
        viewModel.getState().observeForever(state -> latest = state);
        viewModel.getEvents().observeForever(event -> {
            OrderEvent value = event.consume();
            if (value != null) {
                events.add(value);
            }
        });
    }

    private OrderDetail detail() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    private static Order order(Fulfilment fulfilment, OrderStatus status) {
        return OrderScreenFixtures.in(OrderScreenFixtures.pending(ID, 43, fulfilment), status);
    }

    @Test
    public void showsTheOrderWithTheCustomersMobile() {
        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));

        assertEquals("WR-0043", detail().getOrder().getNumber().getValue());
        assertEquals("+63 917 123 4567", detail().getMobile().display());
        assertEquals(OrderAction.ACCEPT, detail().getPrimaryAction());
    }

    @Test
    public void mobileIsMissingWhenTheCustomerCannotBeRead() {
        customers = new FakeCustomerRepository();

        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));

        assertNull(detail().getMobile());
    }

    @Test
    public void overflowOffersDeclineWhilePending() {
        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));

        assertEquals(List.of(OrderDetail.Overflow.DECLINE), detail().getOverflow());
    }

    @Test
    public void riderNoteIsOfferedOnlyForDeliveredOrdersInProgress() {
        open(order(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));
        assertEquals(List.of(OrderDetail.Overflow.RIDER_NOTE), detail().getOverflow());
    }

    @Test
    public void riderNoteIsNotOfferedForPickupOrders() {
        open(order(Fulfilment.PICKUP, OrderStatus.ACCEPTED));
        assertTrue(detail().getOverflow().isEmpty());
    }

    @Test
    public void riderNoteIsNotOfferedOnceTheOrderIsDone() {
        open(HandlingFixtures.completedPaid(Fulfilment.DELIVERY).toBuilder().id(ID).build());
        assertEquals(List.of(OrderDetail.Overflow.VOID), detail().getOverflow());
    }

    @Test
    public void riderNoteIsOfferedWhileOutForDelivery() {
        open(order(Fulfilment.FETCH_REFILL, OrderStatus.OUT_FOR_DELIVERY));
        assertEquals(List.of(OrderDetail.Overflow.RIDER_NOTE), detail().getOverflow());
        assertEquals(OrderAction.COMPLETE, detail().getPrimaryAction());
    }

    @Test
    public void primaryActionRunsASimpleStepAtOnce() {
        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));

        viewModel.onPrimaryAction();

        assertEquals(OrderStatus.ACCEPTED, orders.getOrder(ID).getStatus());
        assertEquals(OrderNotice.of(OrderNotice.Kind.ACCEPTED, "WR-0043"), events.get(0).getNotice());
        assertEquals(OrderStatus.ACCEPTED, detail().getOrder().getStatus());
        assertEquals(OrderAction.START_PREPARING, detail().getPrimaryAction());
    }

    @Test
    public void primaryActionOpensTheCompleteSheet() {
        open(order(Fulfilment.PICKUP, OrderStatus.READY_FOR_PICKUP));

        viewModel.onPrimaryAction();

        assertEquals(OrderSheetKind.COMPLETE, events.get(0).getSheet());
        assertEquals(ID, events.get(0).getOrderId());
    }

    @Test
    public void overflowEntriesOpenTheirSheets() {
        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));
        viewModel.onOverflow(OrderDetail.Overflow.DECLINE);
        assertEquals(OrderSheetKind.DECLINE, events.get(0).getSheet());

        orders.putOrder(order(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));
        viewModel.onOverflow(OrderDetail.Overflow.RIDER_NOTE);
        assertEquals(OrderSheetKind.RIDER_NOTE, events.get(1).getSheet());

        orders.putOrder(HandlingFixtures.completedPaid(Fulfilment.DELIVERY).toBuilder().id(ID).build());
        viewModel.onOverflow(OrderDetail.Overflow.VOID);
        assertEquals(OrderSheetKind.VOID, events.get(2).getSheet());
    }

    @Test
    public void declinedOrderKeepsItsReason() {
        Order declined = OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY)
                .declined(DeclineReason.NO_RIDER, null, OrderScreenFixtures.NOW);

        open(declined);

        assertEquals(DeclineReason.NO_RIDER, detail().getOrder().getDeclineReason());
        assertNull(detail().getPrimaryAction());
        assertTrue(detail().getOverflow().isEmpty());
    }

    @Test
    public void offlineBlocksTheStep() {
        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));
        network.setOnline(false);

        viewModel.onPrimaryAction();

        assertEquals(OrderStatus.PENDING, orders.getOrder(ID).getStatus());
        assertEquals(OrderNotice.Kind.NEEDS_INTERNET, events.get(0).getNotice().getKind());
    }

    @Test
    public void staleStepShowsTheMessageAndFollowsTheLatest() {
        open(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY));
        orders.setFailure(AppError.of(AppError.Kind.INVALID_INPUT, "stale"));

        viewModel.onPrimaryAction();

        assertEquals(OrderNotice.Kind.STALE, events.get(0).getNotice().getKind());
    }

    @Test
    public void missingOrderIsAnError() {
        OwnerOrderActions actions = new OwnerOrderActions(orders, network, new CompletionBuilder(
                new StockCalculator(), Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        viewModel = new OwnerOrderDetailViewModel(new SavedStateHandle(Map.of(
                OwnerOrderDetailViewModel.ARG_ORDER_ID, "nope")), orders, customers, actions);
        viewModel.getState().observeForever(state -> latest = state);

        assertEquals(UiState.Status.ERROR, latest.getStatus());
        assertEquals(AppError.Kind.NOT_FOUND, latest.getError().getKind());
    }

    @Test
    public void needsAnOrderId() {
        OwnerOrderActions actions = new OwnerOrderActions(orders, network, new CompletionBuilder(
                new StockCalculator(), Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        assertThrows(IllegalArgumentException.class, () -> new OwnerOrderDetailViewModel(
                new SavedStateHandle(), orders, customers, actions));
    }
}
