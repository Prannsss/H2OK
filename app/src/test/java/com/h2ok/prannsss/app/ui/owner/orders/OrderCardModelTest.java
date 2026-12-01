package com.h2ok.prannsss.app.ui.owner.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.domain.order.OrderAction;

import org.junit.Test;

public class OrderCardModelTest {

    private static OrderAction actionOf(Fulfilment fulfilment, OrderStatus status) {
        Order base = OrderScreenFixtures.pending("o", 1, fulfilment);
        Order order;
        switch (status) {
            case COMPLETED:
                order = HandlingFixtures.completedPaid(fulfilment);
                break;
            case DECLINED:
                order = base.declined(DeclineReason.NO_RIDER, null, OrderScreenFixtures.NOW);
                break;
            case CANCELLED:
                order = base.cancelled(OrderScreenFixtures.NOW);
                break;
            default:
                order = OrderScreenFixtures.in(base, status);
                break;
        }
        return OrderCardModel.of(order, OrderScreenFixtures.NOW).getPrimaryAction();
    }

    @Test
    public void deliveryOrdersGoAcceptPrepareOutComplete() {
        assertEquals(OrderAction.ACCEPT, actionOf(Fulfilment.DELIVERY, OrderStatus.PENDING));
        assertEquals(OrderAction.START_PREPARING, actionOf(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));
        assertEquals(OrderAction.OUT_FOR_DELIVERY, actionOf(Fulfilment.DELIVERY, OrderStatus.PREPARING));
        assertEquals(OrderAction.COMPLETE, actionOf(Fulfilment.DELIVERY, OrderStatus.OUT_FOR_DELIVERY));
    }

    @Test
    public void fetchAndRefillOrdersAlsoGoOutForDelivery() {
        assertEquals(OrderAction.OUT_FOR_DELIVERY, actionOf(Fulfilment.FETCH_REFILL, OrderStatus.PREPARING));
    }

    @Test
    public void pickupOrdersGoReadyForPickupThenComplete() {
        assertEquals(OrderAction.READY_FOR_PICKUP, actionOf(Fulfilment.PICKUP, OrderStatus.PREPARING));
        assertEquals(OrderAction.COMPLETE, actionOf(Fulfilment.PICKUP, OrderStatus.READY_FOR_PICKUP));
    }

    @Test
    public void finishedOrdersHaveNoAction() {
        assertNull(actionOf(Fulfilment.DELIVERY, OrderStatus.COMPLETED));
        assertNull(actionOf(Fulfilment.DELIVERY, OrderStatus.DECLINED));
        assertNull(actionOf(Fulfilment.PICKUP, OrderStatus.CANCELLED));
    }

    @Test
    public void onlyAPendingOrderCreatedInTheLastMinuteIsFresh() {
        Order recent = OrderScreenFixtures.pending("o", 1, Fulfilment.DELIVERY,
                com.h2ok.prannsss.app.domain.model.PaymentMethod.CASH,
                OrderScreenFixtures.NOW.minusSeconds(59));
        Order old = recent.toBuilder().createdAt(OrderScreenFixtures.NOW.minusSeconds(61)).build();

        assertTrue(OrderCardModel.of(recent, OrderScreenFixtures.NOW).isFresh());
        assertFalse(OrderCardModel.of(old, OrderScreenFixtures.NOW).isFresh());
        assertFalse(OrderCardModel.of(OrderScreenFixtures.in(recent, OrderStatus.ACCEPTED),
                OrderScreenFixtures.NOW).isFresh());
    }
}
