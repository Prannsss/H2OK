package com.h2ok.prannsss.app.ui.buyer.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderProgress;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

public class OrderTrackingViewModelTest {

    private static final Instant NOW = AppOrderFixtures.NOW;
    private static final String ID = "o43";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeStationRepository station;
    private FakeNetworkStatus network;
    private TrackingMessage lastMessage;

    @Before
    public void setUp() {
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
        lastMessage = null;
    }

    private OrderTrackingViewModel open() {
        OrderTrackingViewModel viewModel = new OrderTrackingViewModel(
                new SavedStateHandle(Map.of(OrderTrackingViewModel.ARG_ORDER_ID, ID)), orders, station,
                network);
        viewModel.getState().observeForever(state -> { });
        viewModel.getMessages().observeForever(event -> {
            TrackingMessage message = event.consume();
            if (message != null) {
                lastMessage = message;
            }
        });
        return viewModel;
    }

    private static OrderTracking tracking(OrderTrackingViewModel viewModel) {
        UiState<OrderTracking> state = viewModel.getState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    @Test
    public void showsTheOrderWithItsNumberAndTheStationPhone() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));

        OrderTracking tracking = tracking(open());

        assertEquals("WR-0043", tracking.getOrder().getNumber().getValue());
        assertEquals(StationSettings.defaults().getPhone(), tracking.getStationPhone());
    }

    @Test
    public void everyStatusHighlightsItsOwnStepWithTimesForReachedSteps() {
        OrderStatus[] flow = {OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
            OrderStatus.OUT_FOR_DELIVERY, OrderStatus.COMPLETED};
        for (OrderStatus status : flow) {
            orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
            orders.putOrder(BuyerFixtures.cashOrder(ID, 43, status, NOW));

            OrderTracking tracking = tracking(open());

            int current = 0;
            for (OrderProgress.Step step : tracking.getSteps()) {
                if (step.getState() == OrderProgress.State.CURRENT) {
                    assertEquals(status, step.getStatus());
                    current++;
                }
                if (step.getState() != OrderProgress.State.UPCOMING) {
                    assertNotNull(status + " " + step.getStatus(), step.getAt());
                }
            }
            assertEquals(status.name(), 1, current);
        }
    }

    @Test
    public void cancelledAndDeclinedOrdersEndTheTimelineOnTheirStatus() {
        for (OrderStatus status : new OrderStatus[] {OrderStatus.CANCELLED, OrderStatus.DECLINED}) {
            orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
            orders.putOrder(BuyerFixtures.cashOrder(ID, 43, status, NOW));

            OrderTracking tracking = tracking(open());

            OrderProgress.Step last = tracking.getSteps().get(tracking.getSteps().size() - 1);
            assertEquals(status, last.getStatus());
            assertEquals(OrderProgress.State.CURRENT, last.getState());
            assertFalse(tracking.isCancellable());
        }
    }

    @Test
    public void pickupOrderUsesReadyForPickupInsteadOfOnTheWay() {
        Order delivery = BuyerFixtures.cashOrder(ID, 43, OrderStatus.PREPARING, NOW);
        Order pickup = delivery.toBuilder().fulfilment(Fulfilment.PICKUP)
                .deliveryFeeCentavos(0L).totalCentavos(delivery.getSubtotalCentavos())
                .deliveryAddress(null).slot(null, null).build();
        orders.putOrder(pickup);

        OrderTracking tracking = tracking(open());

        assertEquals(OrderStatus.READY_FOR_PICKUP, tracking.getSteps().get(3).getStatus());
    }

    @Test
    public void cancelIsOnlyOfferedWhilePending() {
        for (OrderStatus status : OrderStatus.values()) {
            if (status == OrderStatus.VOIDED) {
                continue;
            }
            orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
            orders.putOrder(BuyerFixtures.cashOrder(ID, 43, status, NOW));

            assertEquals(status.name(), status == OrderStatus.PENDING, tracking(open()).isCancellable());
        }
    }

    @Test
    public void cancelButtonDisappearsLiveWhenTheOwnerMovesTheOrderOn() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));
        OrderTrackingViewModel viewModel = open();
        assertTrue(tracking(viewModel).isCancellable());

        orders.advance(ID, OrderStatus.ACCEPTED, null);

        assertFalse(tracking(viewModel).isCancellable());
        assertEquals(OrderStatus.ACCEPTED, tracking(viewModel).getOrder().getStatus());
    }

    @Test
    public void cancellingAPendingOrderCancelsItInTheRepository() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));
        OrderTrackingViewModel viewModel = open();

        viewModel.cancelOrder();

        assertEquals(OrderStatus.CANCELLED, orders.getOrder(ID).getStatus());
        assertEquals(OrderStatus.CANCELLED, tracking(viewModel).getOrder().getStatus());
        assertFalse(tracking(viewModel).isCancellable());
        assertEquals(TrackingMessage.ORDER_CANCELLED, lastMessage);
        assertFalse(viewModel.getCancelling().getValue());
    }

    @Test
    public void cancellingAfterTheOwnerAcceptedChangesNothing() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));
        OrderTrackingViewModel viewModel = open();
        orders.advance(ID, OrderStatus.ACCEPTED, null);

        viewModel.cancelOrder();

        assertEquals(OrderStatus.ACCEPTED, orders.getOrder(ID).getStatus());
        assertNull(lastMessage);
    }

    @Test
    public void cancellingOfflineIsRefusedWithAMessage() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));
        OrderTrackingViewModel viewModel = open();
        network.setOnline(false);

        viewModel.cancelOrder();

        assertEquals(OrderStatus.PENDING, orders.getOrder(ID).getStatus());
        assertEquals(TrackingMessage.ERROR_NEEDS_INTERNET, lastMessage);
    }

    @Test
    public void aRulesRefusalSaysTheStationAlreadyMovedOn() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));
        OrderTrackingViewModel viewModel = open();
        orders.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "rules"));

        viewModel.cancelOrder();

        assertEquals(TrackingMessage.CANNOT_CANCEL, lastMessage);
    }

    @Test
    public void cancelledDemoPaymentReadsRefundedDemo() {
        orders.putOrder(BuyerFixtures.gcashOrder(ID, 43, OrderStatus.PENDING, NOW));
        OrderTrackingViewModel viewModel = open();
        assertEquals(R.string.buyer_payment_status_paid,
                BuyerOrderLabels.paymentStatusLabel(tracking(viewModel).getOrder()));

        viewModel.cancelOrder();

        Order cancelled = tracking(viewModel).getOrder();
        assertEquals(PaymentStatus.PAID, cancelled.getPaymentStatus());
        assertTrue(cancelled.isRefundedDemo());
        assertEquals(R.string.buyer_payment_refunded_demo, BuyerOrderLabels.paymentStatusLabel(cancelled));
    }

    @Test
    public void cashOrderIsNeverRefundedDemo() {
        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.CANCELLED, NOW));

        Order order = tracking(open()).getOrder();

        assertFalse(order.isRefundedDemo());
        assertEquals(R.string.buyer_payment_status_unpaid, BuyerOrderLabels.paymentStatusLabel(order));
    }

    @Test
    public void unknownOrderShowsNotFoundAndRetryRecovers() {
        OrderTrackingViewModel viewModel = open();

        UiState<OrderTracking> state = viewModel.getState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NOT_FOUND, state.getError().getKind());

        orders.putOrder(BuyerFixtures.cashOrder(ID, 43, OrderStatus.PENDING, NOW));
        viewModel.retry();

        assertEquals(UiState.Status.SUCCESS, viewModel.getState().getValue().getStatus());
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingOrderIdIsRejected() {
        new OrderTrackingViewModel(new SavedStateHandle(), orders, station, network);
    }
}
