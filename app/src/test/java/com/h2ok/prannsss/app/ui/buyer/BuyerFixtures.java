package com.h2ok.prannsss.app.ui.buyer;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderProgress;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Test helper: buyer orders in any status, built from the placed delivery fixture. */
public final class BuyerFixtures {

    private static final long STEP_SECONDS = 300L;

    private BuyerFixtures() {
    }

    /** A cash delivery of 3 round 5-gal, in the given status, with a history up to that status. */
    public static Order cashOrder(String id, int sequence, OrderStatus status, Instant createdAt) {
        Order.Builder builder = AppOrderFixtures.placedDelivery().toBuilder()
                .id(id)
                .number(OrderNumber.assigned(sequence))
                .createdAt(createdAt);
        return finish(builder, status, createdAt, Fulfilment.DELIVERY).build();
    }

    /** The same order paid with demo GCash. */
    public static Order gcashOrder(String id, int sequence, OrderStatus status, Instant createdAt) {
        Order.Builder builder = AppOrderFixtures.placedDelivery().toBuilder()
                .id(id)
                .number(OrderNumber.assigned(sequence))
                .createdAt(createdAt)
                .paymentMethod(PaymentMethod.GCASH)
                .paymentRef("GC-DEMO-8F3K21")
                .paymentStatus(PaymentStatus.PAID);
        return finish(builder, status, createdAt, Fulfilment.DELIVERY).build();
    }

    private static Order.Builder finish(Order.Builder builder, OrderStatus status, Instant createdAt,
            Fulfilment fulfilment) {
        List<StatusChange> history = new ArrayList<>();
        history.add(new StatusChange(OrderStatus.PENDING, createdAt));
        List<OrderStatus> flow = OrderProgress.flow(fulfilment);
        int index = flow.indexOf(status);
        for (int i = 1; i <= index; i++) {
            history.add(new StatusChange(flow.get(i), createdAt.plusSeconds(i * STEP_SECONDS)));
        }
        builder.status(status);
        if (status == OrderStatus.COMPLETED) {
            builder.paymentStatus(PaymentStatus.PAID);
        }
        if (status == OrderStatus.CANCELLED || status == OrderStatus.DECLINED) {
            Instant at = createdAt.plusSeconds(STEP_SECONDS);
            history.add(new StatusChange(status, at));
            if (status == OrderStatus.CANCELLED) {
                builder.cancelledAt(at);
            }
        }
        return builder.statusHistory(history);
    }
}
