package com.h2ok.prannsss.app.notifications.push;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

import org.junit.Test;

public class OrderTrackerPlanTest {

    @Test
    public void stepsAdvanceAcceptedPreparingOutForDeliveryDelivered() {
        assertStep(OrderStatus.ACCEPTED, 1, OrderTrackerPlan.Label.ACCEPTED, OrderTrackerPlan.Action.TRACK);
        assertStep(OrderStatus.PREPARING, 2, OrderTrackerPlan.Label.PREPARING, OrderTrackerPlan.Action.TRACK);
        assertStep(OrderStatus.OUT_FOR_DELIVERY, 3, OrderTrackerPlan.Label.OUT_FOR_DELIVERY,
                OrderTrackerPlan.Action.TRACK);
        assertStep(OrderStatus.COMPLETED, 4, OrderTrackerPlan.Label.DELIVERED, OrderTrackerPlan.Action.FINISH);
    }

    @Test
    public void readyForPickupSharesTheThirdStep() {
        assertStep(OrderStatus.READY_FOR_PICKUP, 3, OrderTrackerPlan.Label.READY_FOR_PICKUP,
                OrderTrackerPlan.Action.TRACK);
    }

    @Test
    public void endedOrdersRemoveTheTracker() {
        for (OrderStatus status : new OrderStatus[] {OrderStatus.DECLINED, OrderStatus.CANCELLED,
                OrderStatus.VOIDED}) {
            OrderTrackerPlan plan = OrderTrackerPlan.of(status);
            assertEquals(status.name(), OrderTrackerPlan.Action.END, plan.getAction());
            assertEquals(0, plan.getStep());
            assertNull(plan.getLabel());
        }
    }

    @Test
    public void aPendingOrderHasNoTrackerYet() {
        assertEquals(OrderTrackerPlan.Action.NONE, OrderTrackerPlan.of(OrderStatus.PENDING).getAction());
    }

    @Test
    public void everyStatusMapsAndStepsNeverPassTheTotal() {
        for (OrderStatus status : OrderStatus.values()) {
            OrderTrackerPlan plan = OrderTrackerPlan.of(status);
            assertNotNull(status.name(), plan);
            assertTrue(status.name(), plan.getStep() >= 0 && plan.getStep() <= OrderTrackerPlan.TOTAL_STEPS);
        }
    }

    @Test
    public void stepsOnlyGrowAlongTheHappyPath() {
        OrderStatus[] path = {OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY,
                OrderStatus.COMPLETED};
        int before = 0;
        for (OrderStatus status : path) {
            int step = OrderTrackerPlan.of(status).getStep();
            assertTrue(step > before);
            before = step;
        }
    }

    private static void assertStep(OrderStatus status, int step, OrderTrackerPlan.Label label,
            OrderTrackerPlan.Action action) {
        OrderTrackerPlan plan = OrderTrackerPlan.of(status);
        assertEquals(step, plan.getStep());
        assertEquals(label, plan.getLabel());
        assertEquals(action, plan.getAction());
    }
}
