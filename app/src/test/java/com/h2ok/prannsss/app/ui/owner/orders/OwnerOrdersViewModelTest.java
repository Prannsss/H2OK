package com.h2ok.prannsss.app.ui.owner.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class OwnerOrdersViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private MutableClock clock;
    private FakeOrderRepository orders;
    private FakeNetworkStatus network;
    private OwnerOrdersViewModel viewModel;
    private UiState<OrdersContent> latest;
    private final List<OrderEvent> events = new ArrayList<>();

    @Before
    public void setUp() {
        clock = new MutableClock(OrderScreenFixtures.NOW);
        orders = new FakeOrderRepository(clock);
        network = new FakeNetworkStatus();
    }

    private void open() {
        OwnerOrderActions actions = new OwnerOrderActions(orders, network,
                new CompletionBuilder(new StockCalculator(), clock));
        viewModel = new OwnerOrdersViewModel(orders, actions, clock);
        viewModel.getState().observeForever(state -> latest = state);
        viewModel.getEvents().observeForever(event -> {
            OrderEvent value = event.consume();
            if (value != null) {
                events.add(value);
            }
        });
    }

    private OrdersContent content() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    private void put(Order order) {
        orders.putOrder(order);
    }

    private OrderNotice lastNotice() {
        assertFalse(events.isEmpty());
        OrderNotice notice = events.get(events.size() - 1).getNotice();
        assertNotNull(notice);
        return notice;
    }

    @Test
    public void groupsOrdersAndCountsEachSegment() {
        put(OrderScreenFixtures.pending("p1", 1, Fulfilment.DELIVERY));
        put(OrderScreenFixtures.pending("p2", 2, Fulfilment.PICKUP));
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("a1", 3, Fulfilment.DELIVERY),
                OrderStatus.ACCEPTED));
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("a2", 4, Fulfilment.DELIVERY),
                OrderStatus.PREPARING));
        put(HandlingFixtures.completedPaid(Fulfilment.DELIVERY).toBuilder().id("d1").build());

        open();

        OrdersContent content = content();
        assertEquals(2, content.getNewCount());
        assertEquals(2, content.getActiveCount());
        assertEquals(1, content.getDoneCount());
        assertEquals(OrderQueue.Segment.NEW, content.getSegment());
        assertEquals(2, content.getCards().size());
    }

    @Test
    public void newOrdersKeepTheOldestOnTop() {
        put(OrderScreenFixtures.pending("late", 2, Fulfilment.DELIVERY, PaymentMethod.CASH,
                OrderScreenFixtures.NOW.minusSeconds(30)));
        put(OrderScreenFixtures.pending("early", 1, Fulfilment.DELIVERY, PaymentMethod.CASH,
                OrderScreenFixtures.NOW.minusSeconds(900)));

        open();

        assertEquals("early", content().getCards().get(0).getOrder().getId());
        assertEquals("late", content().getCards().get(1).getOrder().getId());
    }

    @Test
    public void selectingASegmentListsItsOrders() {
        put(OrderScreenFixtures.pending("p1", 1, Fulfilment.DELIVERY));
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("a1", 2, Fulfilment.PICKUP),
                OrderStatus.ACCEPTED));
        open();

        viewModel.selectSegment(OrderQueue.Segment.ACTIVE);

        assertEquals(OrderQueue.Segment.ACTIVE, content().getSegment());
        assertEquals(1, content().getCards().size());
        assertEquals("a1", content().getCards().get(0).getOrder().getId());
        assertEquals(1, content().getNewCount());
    }

    @Test
    public void emptySegmentHasNoCards() {
        open();

        assertTrue(content().getCards().isEmpty());
        assertEquals(0, content().getNewCount());
    }

    @Test
    public void oneTapAcceptMovesTheOrderAndSaysSo() {
        Order order = OrderScreenFixtures.pending("p1", 43, Fulfilment.DELIVERY);
        put(order);
        open();

        viewModel.onPrimaryAction("p1", OrderAction.ACCEPT);

        assertEquals(OrderStatus.ACCEPTED, orders.getOrder("p1").getStatus());
        assertEquals(OrderNotice.of(OrderNotice.Kind.ACCEPTED, "WR-0043"), lastNotice());
        assertEquals(0, content().getNewCount());
        assertEquals(1, content().getActiveCount());
    }

    @Test
    public void oneTapStepsWalkADeliveryOrderToTheHandover() {
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("p1", 5, Fulfilment.DELIVERY),
                OrderStatus.ACCEPTED));
        open();

        viewModel.onPrimaryAction("p1", OrderAction.START_PREPARING);

        assertEquals(OrderStatus.PREPARING, orders.getOrder("p1").getStatus());
        assertEquals(OrderNotice.Kind.PREPARING, lastNotice().getKind());
    }

    @Test
    public void readyForPickupIsOneTapForPickupOrders() {
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("p1", 6, Fulfilment.PICKUP),
                OrderStatus.PREPARING));
        open();

        viewModel.onPrimaryAction("p1", OrderAction.READY_FOR_PICKUP);

        assertEquals(OrderStatus.READY_FOR_PICKUP, orders.getOrder("p1").getStatus());
        assertEquals(OrderNotice.Kind.READY_FOR_PICKUP, lastNotice().getKind());
    }

    @Test
    public void outForDeliveryAsksForAnOptionalRiderNoteFirst() {
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("p1", 7, Fulfilment.DELIVERY),
                OrderStatus.PREPARING));
        open();

        viewModel.onPrimaryAction("p1", OrderAction.OUT_FOR_DELIVERY);

        assertEquals(OrderStatus.PREPARING, orders.getOrder("p1").getStatus());
        OrderEvent event = events.get(0);
        assertEquals(OrderSheetKind.DISPATCH_NOTE, event.getSheet());
        assertEquals("p1", event.getOrderId());
    }

    @Test
    public void completeOpensTheCompleteSheet() {
        put(OrderScreenFixtures.in(OrderScreenFixtures.pending("p1", 8, Fulfilment.DELIVERY),
                OrderStatus.OUT_FOR_DELIVERY));
        open();
        viewModel.selectSegment(OrderQueue.Segment.ACTIVE);

        viewModel.onPrimaryAction("p1", OrderAction.COMPLETE);

        assertEquals(OrderSheetKind.COMPLETE, events.get(0).getSheet());
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, orders.getOrder("p1").getStatus());
    }

    @Test
    public void offlineBlocksTheOneTapActionAndSaysSo() {
        put(OrderScreenFixtures.pending("p1", 9, Fulfilment.DELIVERY));
        open();
        network.setOnline(false);

        viewModel.onPrimaryAction("p1", OrderAction.ACCEPT);

        assertEquals(OrderStatus.PENDING, orders.getOrder("p1").getStatus());
        assertEquals(OrderNotice.Kind.NEEDS_INTERNET, lastNotice().getKind());
    }

    @Test
    public void staleOrderShowsTheChangedElsewhereMessage() {
        put(OrderScreenFixtures.pending("p1", 10, Fulfilment.DELIVERY));
        open();
        orders.setFailure(AppError.of(AppError.Kind.INVALID_INPUT, "The order is now CANCELLED"));

        viewModel.onPrimaryAction("p1", OrderAction.ACCEPT);

        assertEquals(OrderNotice.Kind.STALE, lastNotice().getKind());
    }

    @Test
    public void otherFailuresShowTheGenericMessage() {
        put(OrderScreenFixtures.pending("p1", 11, Fulfilment.DELIVERY));
        open();
        orders.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.onPrimaryAction("p1", OrderAction.ACCEPT);

        assertEquals(OrderNotice.Kind.FAILED, lastNotice().getKind());
    }

    @Test
    public void unknownOrderIdDoesNothing() {
        open();

        viewModel.onPrimaryAction("missing", OrderAction.ACCEPT);

        assertTrue(events.isEmpty());
    }

    @Test
    public void newOrderIsHighlightedForAMinuteOnly() {
        put(OrderScreenFixtures.pending("p1", 12, Fulfilment.DELIVERY, PaymentMethod.CASH,
                OrderScreenFixtures.NOW.minusSeconds(20)));
        open();
        assertTrue(content().getCards().get(0).isFresh());

        clock.advance(Duration.ofMinutes(2));
        viewModel.regroup();

        assertFalse(content().getCards().get(0).isFresh());
    }

    @Test
    public void regroupingDropsDoneOrdersOlderThanTheWindow() {
        put(HandlingFixtures.completedPaid(Fulfilment.DELIVERY).toBuilder().id("d1").build());
        open();
        viewModel.selectSegment(OrderQueue.Segment.DONE);
        assertEquals(1, content().getDoneCount());

        clock.advance(Duration.ofDays(9));
        viewModel.regroup();

        assertEquals(0, content().getDoneCount());
        assertTrue(content().getCards().isEmpty());
    }

    @Test
    public void walkInSalesNeverShowUp() {
        open();

        assertNull(latest.getError());
        assertEquals(0, content().getDoneCount());
    }
}
