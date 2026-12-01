package com.h2ok.prannsss.app.ui.buyer.orders;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.BuyerOrders;

import java.util.List;
import java.util.Objects;

/** A buyer's orders split into "In progress" and "Past", each newest first. Immutable. */
public final class OrdersList {

    private final List<Order> inProgress;
    private final List<Order> past;

    private OrdersList(List<Order> inProgress, List<Order> past) {
        this.inProgress = inProgress;
        this.past = past;
    }

    /**
     * Splits a buyer's orders.
     *
     * @param orders all of the buyer's orders, required
     * @return the sections
     */
    @NonNull
    public static OrdersList of(@NonNull List<Order> orders) {
        return new OrdersList(BuyerOrders.inProgress(orders), BuyerOrders.past(orders));
    }

    /**
     * Returns the orders the station is still handling.
     *
     * @return an unmodifiable list, newest first
     */
    @NonNull
    public List<Order> getInProgress() {
        return inProgress;
    }

    /**
     * Returns the finished orders.
     *
     * @return an unmodifiable list, newest first
     */
    @NonNull
    public List<Order> getPast() {
        return past;
    }

    /**
     * Tells whether the buyer has no orders at all.
     *
     * @return true when both sections are empty
     */
    public boolean isEmpty() {
        return inProgress.isEmpty() && past.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrdersList)) {
            return false;
        }
        OrdersList other = (OrdersList) o;
        return inProgress.equals(other.inProgress) && past.equals(other.past);
    }

    @Override
    public int hashCode() {
        return Objects.hash(inProgress, past);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrdersList{inProgress=" + inProgress.size() + ", past=" + past.size() + '}';
    }
}
