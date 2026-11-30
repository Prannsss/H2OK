package com.h2ok.prannsss.app.ui.buyer.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

public class OrdersViewModelTest {

    private static final Instant NOW = AppOrderFixtures.NOW;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeOrderRepository orders;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private OrdersViewModel open() {
        OrdersViewModel viewModel = new OrdersViewModel(auth, orders);
        viewModel.getState().observeForever(state -> { });
        return viewModel;
    }

    private static OrdersList list(OrdersViewModel viewModel) {
        UiState<OrdersList> state = viewModel.getState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    private static List<String> ids(List<Order> orders) {
        return orders.stream().map(Order::getId).collect(Collectors.toList());
    }

    @Test
    public void noOrdersGivesAnEmptyList() {
        assertTrue(list(open()).isEmpty());
    }

    @Test
    public void ordersSplitIntoInProgressAndPastNewestFirst() {
        orders.putOrder(BuyerFixtures.cashOrder("past1", 1, OrderStatus.COMPLETED, NOW.minusSeconds(9_000)));
        orders.putOrder(BuyerFixtures.cashOrder("past2", 2, OrderStatus.CANCELLED, NOW.minusSeconds(4_000)));
        orders.putOrder(BuyerFixtures.cashOrder("live1", 3, OrderStatus.PREPARING, NOW.minusSeconds(3_000)));
        orders.putOrder(BuyerFixtures.cashOrder("live2", 4, OrderStatus.PENDING, NOW.minusSeconds(60)));

        OrdersList sections = list(open());

        assertEquals(List.of("live2", "live1"), ids(sections.getInProgress()));
        assertEquals(List.of("past2", "past1"), ids(sections.getPast()));
    }

    @Test
    public void orderMovesToPastWhenTheOwnerCompletesIt() {
        orders.putOrder(BuyerFixtures.cashOrder("o1", 1, OrderStatus.OUT_FOR_DELIVERY, NOW));
        OrdersViewModel viewModel = open();
        assertEquals(1, list(viewModel).getInProgress().size());

        orders.advance("o1", OrderStatus.COMPLETED, PaymentStatus.PAID);

        assertTrue(list(viewModel).getInProgress().isEmpty());
        assertEquals(List.of("o1"), ids(list(viewModel).getPast()));
    }

    @Test
    public void onlyTheSignedInBuyersOrdersAreListed() {
        orders.putOrder(BuyerFixtures.cashOrder("mine", 1, OrderStatus.PENDING, NOW));
        orders.putOrder(BuyerFixtures.cashOrder("theirs", 2, OrderStatus.PENDING, NOW).toBuilder()
                .buyerUid("other").build());

        assertEquals(List.of("mine"), ids(list(open()).getInProgress()));
    }

    @Test
    public void signedOutShowsAnErrorAndRetryRecovers() {
        auth.setSignedIn(null, null);
        OrdersViewModel viewModel = open();

        UiState<OrdersList> state = viewModel.getState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NOT_SIGNED_IN, state.getError().getKind());

        auth.setSignedIn(AppOrderFixtures.BUYER_UID, null);
        viewModel.retry();

        assertEquals(UiState.Status.SUCCESS, viewModel.getState().getValue().getStatus());
    }
}
