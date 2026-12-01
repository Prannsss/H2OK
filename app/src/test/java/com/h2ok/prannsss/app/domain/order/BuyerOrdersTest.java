package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class BuyerOrdersTest {

    private static final Instant T0 = AppOrderFixtures.NOW;

    private static Order order(String id, int seq, OrderStatus status, long minutesAgo) {
        return BuyerFixtures.cashOrder(id, seq, status, T0.minusSeconds(minutesAgo * 60));
    }

    @Test
    public void activeOrderIsTheNewestOrderThatIsNotFinal() {
        List<Order> orders = List.of(
                order("done", 1, OrderStatus.COMPLETED, 500),
                order("old", 2, OrderStatus.ACCEPTED, 300),
                order("new", 3, OrderStatus.PENDING, 10),
                order("cancelled", 4, OrderStatus.CANCELLED, 5));

        assertEquals("new", BuyerOrders.activeOrder(orders).getId());
    }

    @Test
    public void noActiveOrderWhenEverythingIsFinal() {
        List<Order> orders = List.of(
                order("a", 1, OrderStatus.COMPLETED, 100),
                order("b", 2, OrderStatus.CANCELLED, 50),
                order("c", 3, OrderStatus.DECLINED, 20));

        assertNull(BuyerOrders.activeOrder(orders));
        assertNull(BuyerOrders.activeOrder(List.of()));
    }

    @Test
    public void everyHandlingStatusCountsAsInProgress() {
        for (OrderStatus status : new OrderStatus[] {OrderStatus.PENDING, OrderStatus.ACCEPTED,
            OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP}) {
            assertTrue(status.name(), BuyerOrders.isInProgress(order("x", 1, status, 1)));
        }
        for (OrderStatus status : new OrderStatus[] {OrderStatus.COMPLETED, OrderStatus.CANCELLED,
            OrderStatus.DECLINED}) {
            assertFalse(status.name(), BuyerOrders.isInProgress(order("x", 1, status, 1)));
        }
    }

    @Test
    public void reorderCandidateIsTheNewestCompletedOrCancelledOrder() {
        List<Order> orders = List.of(
                order("completedOld", 1, OrderStatus.COMPLETED, 900),
                order("cancelledNew", 2, OrderStatus.CANCELLED, 100),
                order("declined", 3, OrderStatus.DECLINED, 50),
                order("active", 4, OrderStatus.PREPARING, 10));

        assertEquals("cancelledNew", BuyerOrders.reorderCandidate(orders).getId());
    }

    @Test
    public void reorderCandidateIgnoresDeclinedAndInProgressOrders() {
        List<Order> orders = List.of(
                order("declined", 1, OrderStatus.DECLINED, 50),
                order("active", 2, OrderStatus.PENDING, 10));

        assertNull(BuyerOrders.reorderCandidate(orders));
    }

    @Test
    public void sectionsAreSortedNewestFirst() {
        List<Order> orders = List.of(
                order("p1", 1, OrderStatus.COMPLETED, 700),
                order("a1", 2, OrderStatus.PENDING, 30),
                order("p2", 3, OrderStatus.CANCELLED, 200),
                order("a2", 4, OrderStatus.ACCEPTED, 60));

        assertEquals(List.of("a1", "a2"), ids(BuyerOrders.inProgress(orders)));
        assertEquals(List.of("p2", "p1"), ids(BuyerOrders.past(orders)));
    }

    private static List<String> ids(List<Order> orders) {
        return orders.stream().map(Order::getId).collect(java.util.stream.Collectors.toList());
    }
}
