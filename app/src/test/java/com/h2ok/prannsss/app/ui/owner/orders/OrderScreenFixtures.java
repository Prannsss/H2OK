package com.h2ok.prannsss.app.ui.owner.orders;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** App orders and customers for the owner order screen tests and previews. */
public final class OrderScreenFixtures {

    /** The moment the owner acts: 9:10 AM in Manila on 2026-11-30. */
    public static final Instant NOW = HandlingFixtures.LATER;

    private OrderScreenFixtures() {
    }

    /** A PENDING order with the given id, number, fulfilment and payment, created at the given time. */
    public static Order pending(String id, int sequence, Fulfilment fulfilment, PaymentMethod method,
            Instant createdAt) {
        return HandlingFixtures.pending(fulfilment, method, 0).toBuilder()
                .id(id)
                .number(OrderNumber.assigned(sequence))
                .createdAt(createdAt)
                .statusHistory(List.of(new StatusChange(OrderStatus.PENDING, createdAt)))
                .build();
    }

    /** A PENDING cash order created two minutes before {@link #NOW}. */
    public static Order pending(String id, int sequence, Fulfilment fulfilment) {
        return pending(id, sequence, fulfilment, PaymentMethod.CASH, NOW.minusSeconds(120));
    }

    /** The order moved to a status with the history entry at {@link #NOW}. */
    public static Order in(Order order, OrderStatus status) {
        List<StatusChange> history = new ArrayList<>(order.getStatusHistory());
        history.add(new StatusChange(status, NOW));
        return order.toBuilder().status(status).statusHistory(history).build();
    }

    /** A customer with credit on (limit 500 pesos), the given balance and a mobile number. */
    public static Customer customer(long balanceCentavos) {
        return Customer.of(AppOrderFixtures.BUYER_UID, "Maria Santos", PhoneNumber.parse("09171234567"),
                true, 50_000L, balanceCentavos, 0L, 0, AppOrderFixtures.NOW);
    }
}
