package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.StatusNotice;

import java.util.Objects;

/**
 * What {@link ScheduleOrderBuilder} produced for one occurrence: the order to create and the
 * "booked" notice for the buyer's inbox. Immutable.
 */
public final class ScheduledOrderResult {

    private final Order order;
    private final StatusNotice notice;
    private final boolean paymentFellBack;

    ScheduledOrderResult(Order order, boolean paymentFellBack) {
        this.order = Objects.requireNonNull(order, "order");
        this.paymentFellBack = paymentFellBack;
        this.notice = StatusNotice.booked(order, paymentFellBack);
    }

    /**
     * Returns the order to create with {@code OrderRepository.createScheduledOrder}.
     *
     * @return a PENDING SCHEDULE order with the fixed id and a pending {@code OFF-} number
     */
    @NonNull
    public Order getOrder() {
        return order;
    }

    /**
     * Returns the inbox message: BOOKED, or BOOKED_CASH_FALLBACK when the payment fell back. It
     * carries the pending number; the repository calls {@link StatusNotice#withOrderNumber} with
     * the real number it assigns, then {@code toNotification}.
     *
     * @return the notice
     */
    @NonNull
    public StatusNotice getNotice() {
        return notice;
    }

    /**
     * Tells whether the schedule pays by utang but the order was made cash on delivery because the
     * limit is used up (decision D2).
     *
     * @return true after a fall-back
     */
    public boolean isPaymentFellBack() {
        return paymentFellBack;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ScheduledOrderResult)) {
            return false;
        }
        ScheduledOrderResult other = (ScheduledOrderResult) o;
        return paymentFellBack == other.paymentFellBack && order.equals(other.order)
                && notice.equals(other.notice);
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, notice, paymentFellBack);
    }

    @Override
    public String toString() {
        return "ScheduledOrderResult{" + order.getId() + (paymentFellBack ? " cash fallback" : "") + '}';
    }
}
