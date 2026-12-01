package com.h2ok.prannsss.app.ui.buyer.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.order.OrderProgress;

import java.util.List;
import java.util.Objects;

/** What the tracking screen shows: the order, its timeline and the station's phone. Immutable. */
public final class OrderTracking {

    private final Order order;
    private final PhoneNumber stationPhone;
    private final List<OrderProgress.Step> steps;

    /**
     * Creates the model.
     *
     * @param order the order, required
     * @param stationPhone the phone to call, or null when the station settings are unavailable
     */
    public OrderTracking(@NonNull Order order, @Nullable PhoneNumber stationPhone) {
        this.order = Objects.requireNonNull(order, "order");
        this.stationPhone = stationPhone;
        this.steps = OrderProgress.steps(order);
    }

    /**
     * Returns the order.
     *
     * @return the order
     */
    @NonNull
    public Order getOrder() {
        return order;
    }

    /**
     * Returns the station's phone number.
     *
     * @return the number, or null when unknown
     */
    @Nullable
    public PhoneNumber getStationPhone() {
        return stationPhone;
    }

    /**
     * Returns the timeline.
     *
     * @return the steps in display order
     */
    @NonNull
    public List<OrderProgress.Step> getSteps() {
        return steps;
    }

    /**
     * Tells whether the Cancel button should show: only while the order is PENDING.
     *
     * @return true when the buyer can still cancel
     */
    public boolean isCancellable() {
        return order.isCancellable();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderTracking)) {
            return false;
        }
        OrderTracking other = (OrderTracking) o;
        return order.equals(other.order) && Objects.equals(stationPhone, other.stationPhone);
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, stationPhone);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderTracking{" + order.getNumber() + " " + order.getStatus() + '}';
    }
}
