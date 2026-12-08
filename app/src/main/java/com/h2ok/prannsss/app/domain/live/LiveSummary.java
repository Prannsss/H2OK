package com.h2ok.prannsss.app.domain.live;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;

import java.util.List;
import java.util.Objects;

/**
 * What the "Station is live" notification counts: orders waiting for the owner and orders out for
 * delivery. Immutable, no Android types.
 */
public final class LiveSummary {

    private static final LiveSummary EMPTY = new LiveSummary(0, 0);

    private final int newOrders;
    private final int outForDelivery;

    private LiveSummary(int newOrders, int outForDelivery) {
        this.newOrders = newOrders;
        this.outForDelivery = outForDelivery;
    }

    /**
     * Returns the summary with nothing open.
     *
     * @return the empty summary
     */
    @NonNull
    public static LiveSummary empty() {
        return EMPTY;
    }

    /**
     * Creates a summary from counts.
     *
     * @param newOrders orders still PENDING, zero or more
     * @param outForDelivery orders OUT_FOR_DELIVERY, zero or more
     * @return the summary
     * @throws IllegalArgumentException when a count is negative
     */
    @NonNull
    public static LiveSummary of(int newOrders, int outForDelivery) {
        if (newOrders < 0 || outForDelivery < 0) {
            throw new IllegalArgumentException("Counts cannot be negative: " + newOrders + ", " + outForDelivery);
        }
        return new LiveSummary(newOrders, outForDelivery);
    }

    /**
     * Counts the open orders of a queue.
     *
     * @param orders the owner's queue in any order, required
     * @return the summary
     */
    @NonNull
    public static LiveSummary of(@NonNull List<Order> orders) {
        Objects.requireNonNull(orders, "orders");
        int fresh = 0;
        int delivering = 0;
        for (Order order : orders) {
            if (order.getStatus() == OrderStatus.PENDING) {
                fresh++;
            } else if (order.getStatus() == OrderStatus.OUT_FOR_DELIVERY) {
                delivering++;
            }
        }
        return new LiveSummary(fresh, delivering);
    }

    /**
     * Returns how many orders wait for the owner.
     *
     * @return the PENDING count
     */
    public int getNewOrders() {
        return newOrders;
    }

    /**
     * Returns how many orders are out for delivery.
     *
     * @return the OUT_FOR_DELIVERY count
     */
    public int getOutForDelivery() {
        return outForDelivery;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LiveSummary)) {
            return false;
        }
        LiveSummary other = (LiveSummary) o;
        return newOrders == other.newOrders && outForDelivery == other.outForDelivery;
    }

    @Override
    public int hashCode() {
        return Objects.hash(newOrders, outForDelivery);
    }

    @NonNull
    @Override
    public String toString() {
        return "LiveSummary{new=" + newOrders + ", outForDelivery=" + outForDelivery + '}';
    }
}
