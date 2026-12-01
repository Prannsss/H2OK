package com.h2ok.prannsss.app.domain.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class OrderQueueTest {

    /** Tuesday 2026-12-01 10:00 in Manila. */
    private static final Instant NOW = Instant.parse("2026-12-01T02:00:00Z");
    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");

    private static Order order(String id, OrderStatus status, Instant createdAt, Instant lastChange) {
        Order base = HandlingFixtures.pending(Fulfilment.DELIVERY).withId(id);
        List<StatusChange> history = new ArrayList<>();
        history.add(new StatusChange(OrderStatus.PENDING, createdAt));
        if (status != OrderStatus.PENDING) {
            history.add(new StatusChange(status, lastChange));
        }
        Order.Builder b = base.toBuilder().createdAt(createdAt).status(status).statusHistory(history);
        if (status == OrderStatus.CANCELLED) {
            b.cancelledAt(lastChange);
        }
        if (status == OrderStatus.COMPLETED) {
            b.paymentStatus(com.h2ok.prannsss.app.domain.model.PaymentStatus.PAID);
        }
        return b.build();
    }

    private static List<String> ids(List<Order> orders) {
        return orders.stream().map(Order::getId).collect(Collectors.toList());
    }

    @Test
    public void groupsByStatusIntoThreeSegments() {
        List<Order> orders = List.of(
                order("p", OrderStatus.PENDING, NOW.minusSeconds(60), NOW),
                order("a", OrderStatus.ACCEPTED, NOW.minusSeconds(600), NOW),
                order("pr", OrderStatus.PREPARING, NOW.minusSeconds(600), NOW),
                order("o", OrderStatus.OUT_FOR_DELIVERY, NOW.minusSeconds(600), NOW),
                order("r", OrderStatus.READY_FOR_PICKUP, NOW.minusSeconds(600), NOW),
                order("c", OrderStatus.COMPLETED, NOW.minusSeconds(900), NOW.minusSeconds(100)),
                order("x", OrderStatus.CANCELLED, NOW.minusSeconds(900), NOW.minusSeconds(200)));
        OrderQueue queue = OrderQueue.of(orders, NOW, MANILA);
        assertEquals(List.of("p"), ids(queue.getNewOrders()));
        assertEquals(4, queue.count(OrderQueue.Segment.ACTIVE));
        assertEquals(2, queue.count(OrderQueue.Segment.DONE));
        assertEquals(1, queue.count(OrderQueue.Segment.NEW));
        assertEquals(queue.getActiveOrders(), queue.get(OrderQueue.Segment.ACTIVE));
    }

    @Test
    public void walkInSalesAreIgnored() {
        Order walkIn = new Order.Builder().number(com.h2ok.prannsss.app.domain.model.OrderNumber.assigned(9))
                .channel(com.h2ok.prannsss.app.domain.model.Channel.WALK_IN).fulfilment(Fulfilment.PICKUP)
                .status(OrderStatus.COMPLETED).paymentMethod(com.h2ok.prannsss.app.domain.model.PaymentMethod.CASH)
                .paymentStatus(com.h2ok.prannsss.app.domain.model.PaymentStatus.PAID)
                .lines(List.of(com.h2ok.prannsss.app.domain.model.OrderLine.of(
                        com.h2ok.prannsss.app.domain.LineKind.ADDON, "cap", "Cap", 1, 500L)))
                .subtotalCentavos(500L).totalCentavos(500L).createdAt(NOW)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, NOW))).build();
        OrderQueue queue = OrderQueue.of(List.of(walkIn), NOW, MANILA);
        assertEquals(0, queue.count(OrderQueue.Segment.DONE));
    }

    @Test
    public void newOrdersAreOldestFirst() {
        OrderQueue queue = OrderQueue.of(List.of(
                order("late", OrderStatus.PENDING, NOW.minusSeconds(60), NOW),
                order("early", OrderStatus.PENDING, NOW.minusSeconds(3_000), NOW),
                order("mid", OrderStatus.PENDING, NOW.minusSeconds(600), NOW)), NOW, MANILA);
        assertEquals(List.of("early", "mid", "late"), ids(queue.getNewOrders()));
    }

    @Test
    public void activeOrdersSortBySlotStartThenCreatedAt() {
        Instant early = NOW.plusSeconds(3_600);
        Instant late = NOW.plusSeconds(7_200);
        Order a = order("a", OrderStatus.ACCEPTED, NOW.minusSeconds(100), NOW).toBuilder()
                .slot(late, late.plusSeconds(3_600)).build();
        Order b = order("b", OrderStatus.PREPARING, NOW.minusSeconds(500), NOW).toBuilder()
                .slot(early, early.plusSeconds(3_600)).build();
        Order c = order("c", OrderStatus.ACCEPTED, NOW.minusSeconds(900), NOW).toBuilder()
                .slot(early, early.plusSeconds(3_600)).build();
        Order noSlot = HandlingFixtures.at(HandlingFixtures.pending(Fulfilment.PICKUP).withId("pickup"),
                OrderStatus.ACCEPTED);
        OrderQueue queue = OrderQueue.of(List.of(a, noSlot, b, c), NOW, MANILA);
        assertEquals(List.of("c", "b", "a", "pickup"), ids(queue.getActiveOrders()));
    }

    @Test
    public void doneOrdersAreNewestFirst() {
        OrderQueue queue = OrderQueue.of(List.of(
                order("old", OrderStatus.COMPLETED, NOW.minusSeconds(9_000), NOW.minusSeconds(5_000)),
                order("new", OrderStatus.COMPLETED, NOW.minusSeconds(9_000), NOW.minusSeconds(100)),
                order("mid", OrderStatus.CANCELLED, NOW.minusSeconds(9_000), NOW.minusSeconds(2_000))), NOW, MANILA);
        assertEquals(List.of("new", "mid", "old"), ids(queue.getDoneOrders()));
    }

    @Test
    public void doneWindowIsTodayAndTheLastSevenDaysInManila() {
        // Today is 2026-12-01 in Manila, so the oldest day shown is 2026-11-24.
        Instant edgeIn = Instant.parse("2026-11-23T16:00:00Z"); // 2026-11-24 00:00 Manila
        Instant edgeOut = Instant.parse("2026-11-23T15:59:59Z"); // 2026-11-23 23:59:59 Manila
        OrderQueue queue = OrderQueue.of(List.of(
                order("in", OrderStatus.COMPLETED, edgeIn.minusSeconds(60), edgeIn),
                order("out", OrderStatus.COMPLETED, edgeOut.minusSeconds(60), edgeOut)), NOW, MANILA);
        assertEquals(List.of("in"), ids(queue.getDoneOrders()));
    }

    @Test
    public void windowUsesTheGivenZone() {
        Instant at = Instant.parse("2026-11-23T20:00:00Z");
        Order o = order("z", OrderStatus.COMPLETED, at.minusSeconds(60), at);
        // In Manila that is 2026-11-24 04:00, inside; in UTC it is 2026-11-23, outside.
        assertEquals(1, OrderQueue.of(List.of(o), NOW, MANILA).count(OrderQueue.Segment.DONE));
        assertEquals(0, OrderQueue.of(List.of(o), NOW, ZoneId.of("UTC")).count(OrderQueue.Segment.DONE));
    }

    @Test
    public void defaultZoneIsManila() {
        Order o = order("d", OrderStatus.COMPLETED, NOW.minusSeconds(60), NOW);
        assertEquals(OrderQueue.of(List.of(o), NOW, MANILA).getDoneOrders(),
                OrderQueue.of(List.of(o), NOW).getDoneOrders());
        assertTrue(OrderQueue.STATION_ZONE.equals(MANILA));
    }

    @Test
    public void activeAndNewOrdersAreNeverHiddenByAge() {
        Instant ancient = NOW.minusSeconds(20L * 86_400);
        OrderQueue queue = OrderQueue.of(List.of(
                order("p", OrderStatus.PENDING, ancient, ancient),
                order("a", OrderStatus.ACCEPTED, ancient, ancient)), NOW, MANILA);
        assertEquals(1, queue.count(OrderQueue.Segment.NEW));
        assertEquals(1, queue.count(OrderQueue.Segment.ACTIVE));
    }

    @Test
    public void segmentOfMapsEveryStatus() {
        assertEquals(OrderQueue.Segment.NEW, OrderQueue.segmentOf(order("1", OrderStatus.PENDING, NOW, NOW)));
        for (OrderStatus s : new OrderStatus[] {OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP}) {
            assertEquals(OrderQueue.Segment.ACTIVE, OrderQueue.segmentOf(order("1", s, NOW, NOW)));
        }
        assertEquals(OrderQueue.Segment.DONE, OrderQueue.segmentOf(order("1", OrderStatus.CANCELLED, NOW, NOW)));
    }
}
