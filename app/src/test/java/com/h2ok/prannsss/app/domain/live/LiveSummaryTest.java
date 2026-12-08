package com.h2ok.prannsss.app.domain.live;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** The counts behind the "Station is live" notification. */
public class LiveSummaryTest {

    private static final Instant AT = Instant.parse("2026-12-08T01:00:00Z");

    private static Order order(String id, OrderStatus status) {
        return BuyerFixtures.cashOrder(id, 1, status, AT);
    }

    @Test
    public void anEmptyQueueHasNothingOpen() {
        assertEquals(LiveSummary.empty(), LiveSummary.of(new ArrayList<>()));
    }

    @Test
    public void pendingOrdersAreNewAndOutForDeliveryOnesAreCountedSeparately() {
        List<Order> queue = new ArrayList<>();
        queue.add(order("a", OrderStatus.PENDING));
        queue.add(order("b", OrderStatus.PENDING));
        queue.add(order("c", OrderStatus.OUT_FOR_DELIVERY));

        LiveSummary summary = LiveSummary.of(queue);

        assertEquals(2, summary.getNewOrders());
        assertEquals(1, summary.getOutForDelivery());
    }

    @Test
    public void otherStatusesAreNotCounted() {
        List<Order> queue = new ArrayList<>();
        queue.add(order("a", OrderStatus.ACCEPTED));
        queue.add(order("b", OrderStatus.PREPARING));
        queue.add(order("c", OrderStatus.COMPLETED));
        queue.add(order("d", OrderStatus.CANCELLED));
        queue.add(order("e", OrderStatus.DECLINED));

        assertEquals(LiveSummary.empty(), LiveSummary.of(queue));
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeCountsAreRefused() {
        LiveSummary.of(-1, 0);
    }
}
