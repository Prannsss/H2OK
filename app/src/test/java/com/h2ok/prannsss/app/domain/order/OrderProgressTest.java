package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.OrderProgress.State;
import com.h2ok.prannsss.app.domain.order.OrderProgress.Step;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import org.junit.Test;

import java.util.List;

public class OrderProgressTest {

    private static Order order(OrderStatus status) {
        return BuyerFixtures.cashOrder("o1", 43, status, AppOrderFixtures.NOW);
    }

    @Test
    public void deliveryFlowEndsWithOutForDeliveryThenCompleted() {
        assertEquals(List.of(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.OUT_FOR_DELIVERY, OrderStatus.COMPLETED),
                OrderProgress.flow(Fulfilment.DELIVERY));
        assertEquals(OrderStatus.READY_FOR_PICKUP, OrderProgress.flow(Fulfilment.PICKUP).get(3));
        assertEquals(OrderProgress.flow(Fulfilment.DELIVERY), OrderProgress.flow(Fulfilment.FETCH_REFILL));
    }

    @Test
    public void pendingOrderHighlightsOrderSentAndHasATime() {
        List<Step> steps = OrderProgress.steps(order(OrderStatus.PENDING));

        assertEquals(5, steps.size());
        assertEquals(State.CURRENT, steps.get(0).getState());
        assertEquals(AppOrderFixtures.NOW, steps.get(0).getAt());
        for (int i = 1; i < steps.size(); i++) {
            assertEquals(State.UPCOMING, steps.get(i).getState());
            assertNull(steps.get(i).getAt());
        }
    }

    @Test
    public void everyHappyPathStatusHighlightsExactlyItsOwnStep() {
        OrderStatus[] flow = {OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
            OrderStatus.OUT_FOR_DELIVERY, OrderStatus.COMPLETED};
        for (int current = 0; current < flow.length; current++) {
            List<Step> steps = OrderProgress.steps(order(flow[current]));
            for (int i = 0; i < steps.size(); i++) {
                State expected = i < current ? State.DONE : i == current ? State.CURRENT : State.UPCOMING;
                assertEquals(flow[current] + " step " + i, expected, steps.get(i).getState());
                assertEquals(flow[i], steps.get(i).getStatus());
                if (i <= current) {
                    assertNotNull(flow[current] + " time " + i, steps.get(i).getAt());
                }
            }
        }
    }

    @Test
    public void percentGrowsAlongTheFlow() {
        assertEquals(20, OrderProgress.percent(order(OrderStatus.PENDING)));
        assertEquals(40, OrderProgress.percent(order(OrderStatus.ACCEPTED)));
        assertEquals(60, OrderProgress.percent(order(OrderStatus.PREPARING)));
        assertEquals(80, OrderProgress.percent(order(OrderStatus.OUT_FOR_DELIVERY)));
        assertEquals(100, OrderProgress.percent(order(OrderStatus.COMPLETED)));
    }

    @Test
    public void cancelledOrderShowsOrderSentThenCancelledAsCurrent() {
        List<Step> steps = OrderProgress.steps(order(OrderStatus.CANCELLED));

        assertEquals(2, steps.size());
        assertEquals(OrderStatus.PENDING, steps.get(0).getStatus());
        assertEquals(State.DONE, steps.get(0).getState());
        assertEquals(OrderStatus.CANCELLED, steps.get(1).getStatus());
        assertEquals(State.CURRENT, steps.get(1).getState());
        assertNotNull(steps.get(1).getAt());
    }

    @Test
    public void declinedOrderEndsOnDeclined() {
        List<Step> steps = OrderProgress.steps(order(OrderStatus.DECLINED));

        assertEquals(OrderStatus.DECLINED, steps.get(steps.size() - 1).getStatus());
        assertEquals(State.CURRENT, steps.get(steps.size() - 1).getState());
        assertEquals(State.DONE, steps.get(0).getState());
    }
}
