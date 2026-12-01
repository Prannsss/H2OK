package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What the owner's order detail screen shows: the order, the customer's mobile number, the one
 * primary action and the overflow menu. Immutable.
 */
public final class OrderDetail {

    /** Entries of the overflow menu, in display order. */
    public enum Overflow {
        /** Add or change the rider note. */
        RIDER_NOTE,
        /** Decline a PENDING order. */
        DECLINE,
        /** Void a completed order. */
        VOID
    }

    private final Order order;
    private final PhoneNumber mobile;
    private final OrderAction primaryAction;
    private final List<Overflow> overflow;

    private OrderDetail(Order order, PhoneNumber mobile, OrderAction primaryAction,
            List<Overflow> overflow) {
        this.order = order;
        this.mobile = mobile;
        this.primaryAction = primaryAction;
        this.overflow = overflow;
    }

    /**
     * Builds the detail of an order.
     *
     * @param order the order, required
     * @param mobile the customer's mobile number, or null when unknown
     * @return the detail, with the actions {@link OrderTransitions} allows now
     */
    @NonNull
    public static OrderDetail of(@NonNull Order order, @Nullable PhoneNumber mobile) {
        Objects.requireNonNull(order, "order");
        List<Overflow> items = new ArrayList<>();
        if (OrderTransitions.canEditRiderNote(order)) {
            items.add(Overflow.RIDER_NOTE);
        }
        for (OrderAction action : OrderTransitions.secondaryActions(order)) {
            items.add(action == OrderAction.DECLINE ? Overflow.DECLINE : Overflow.VOID);
        }
        return new OrderDetail(order, mobile, OrderTransitions.primaryAction(order),
                List.copyOf(items));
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
     * Returns the customer's mobile number.
     *
     * @return the number, or null when the customer record has none
     */
    @Nullable
    public PhoneNumber getMobile() {
        return mobile;
    }

    /**
     * Returns the action of the big button at the bottom.
     *
     * @return the action, or null when the order is finished
     */
    @Nullable
    public OrderAction getPrimaryAction() {
        return primaryAction;
    }

    /**
     * Returns the entries of the overflow menu.
     *
     * @return an unmodifiable list, empty when the order has no other action
     */
    @NonNull
    public List<Overflow> getOverflow() {
        return overflow;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderDetail)) {
            return false;
        }
        OrderDetail other = (OrderDetail) o;
        return order.equals(other.order) && Objects.equals(mobile, other.mobile)
                && primaryAction == other.primaryAction && overflow.equals(other.overflow);
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, mobile, primaryAction, overflow);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderDetail{" + order.getNumber() + " " + order.getStatus() + '}';
    }
}
