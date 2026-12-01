package com.h2ok.prannsss.app.domain.order;

import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Test helper: app orders in any status for the Stage 5 tests. */
public final class HandlingFixtures {

    /** A moment after {@link AppOrderFixtures#NOW}, when the owner acts. */
    public static final Instant LATER = AppOrderFixtures.NOW.plusSeconds(600);

    private HandlingFixtures() {
    }

    /** A customer with credit on, limit 500 pesos, the given balance; same uid as the buyer. */
    public static Customer creditCustomer(long balanceCentavos) {
        return AppOrderFixtures.customer(true, 50_000L, balanceCentavos);
    }

    /** A PENDING order: 3 round 5-gal purified, the given fulfilment and payment, gallons borrowed. */
    public static Order pending(Fulfilment fulfilment, PaymentMethod method, int borrowedGallons) {
        OrderDraft draft = AppOrderFixtures.deliveryDraft()
                .withFulfilment(fulfilment).withPaymentMethod(method).withBorrowedGallons(borrowedGallons);
        if (fulfilment == Fulfilment.PICKUP) {
            draft = draft.withAddress(null).withSlot(null);
        }
        Customer customer = creditCustomer(0L);
        return AppOrderFixtures.placementBuilder()
                .build(draft, SeedCatalog.catalog(), AppOrderFixtures.settings(), customer, AppOrderFixtures.buyer())
                .withId("order1");
    }

    /** A PENDING cash order with no borrowed gallons. */
    public static Order pending(Fulfilment fulfilment) {
        return pending(fulfilment, PaymentMethod.CASH, 0);
    }

    /** The order moved to a status as if the owner had done it, history included (no checks). */
    public static Order at(Order order, OrderStatus status) {
        List<StatusChange> history = new ArrayList<>(order.getStatusHistory());
        history.add(new StatusChange(status, LATER));
        return order.toBuilder().status(status).statusHistory(history).build();
    }

    /** A COMPLETED, PAID order of the given fulfilment (cash, no checks), for void and notice tests. */
    public static Order completedPaid(Fulfilment fulfilment) {
        Order base = pending(fulfilment);
        List<StatusChange> history = new ArrayList<>(base.getStatusHistory());
        history.add(new StatusChange(OrderStatus.COMPLETED, LATER));
        return base.toBuilder().status(OrderStatus.COMPLETED).paymentStatus(
                com.h2ok.prannsss.app.domain.model.PaymentStatus.PAID).statusHistory(history).build();
    }
}
