package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * What one order card on the owner's Orders tab shows: the order, the moment the list was last
 * grouped, whether it arrived in the last minute, and its one primary action. Immutable.
 */
public final class OrderCardModel {

    /** How long a new order keeps its "New order" highlight. */
    public static final Duration FRESH_FOR = Duration.ofMinutes(1);

    private final Order order;
    private final Instant asOf;
    private final boolean fresh;
    private final OrderAction primaryAction;

    private OrderCardModel(Order order, Instant asOf, boolean fresh, OrderAction primaryAction) {
        this.order = order;
        this.asOf = asOf;
        this.fresh = fresh;
        this.primaryAction = primaryAction;
    }

    /**
     * Builds the card of an order.
     *
     * @param order the order, required
     * @param now the current moment, required
     * @return the card
     */
    @NonNull
    public static OrderCardModel of(@NonNull Order order, @NonNull Instant now) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(now, "now");
        boolean fresh = order.getStatus() == OrderStatus.PENDING
                && order.getCreatedAt().isAfter(now.minus(FRESH_FOR));
        return new OrderCardModel(order, now, fresh, OrderTransitions.primaryAction(order));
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
     * Returns the moment the card was built, which "Today" and "Tomorrow" are relative to.
     *
     * @return the instant
     */
    @NonNull
    public Instant getAsOf() {
        return asOf;
    }

    /**
     * Tells whether the order arrived in the last minute and is still waiting.
     *
     * @return true for the "New order" highlight
     */
    public boolean isFresh() {
        return fresh;
    }

    /**
     * Tells whether a buyer's schedule created the order.
     *
     * @return true for the "Scheduled" tag
     */
    public boolean isScheduled() {
        return order.isScheduled();
    }

    /**
     * Returns the one action the card offers.
     *
     * @return the action, or null for a finished order
     */
    @Nullable
    public OrderAction getPrimaryAction() {
        return primaryAction;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderCardModel)) {
            return false;
        }
        OrderCardModel other = (OrderCardModel) o;
        return fresh == other.fresh && order.equals(other.order) && asOf.equals(other.asOf)
                && primaryAction == other.primaryAction;
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, asOf, fresh, primaryAction);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderCardModel{" + order.getNumber() + " fresh=" + fresh + '}';
    }
}
