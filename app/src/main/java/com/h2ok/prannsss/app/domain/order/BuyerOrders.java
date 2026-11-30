package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Picks the orders a buyer cares about from their order list. No Android dependencies. */
public final class BuyerOrders {

    private static final Comparator<Order> NEWEST_FIRST =
            Comparator.comparing(Order::getCreatedAt).reversed();

    private BuyerOrders() {
    }

    /**
     * Tells whether an order is still being handled by the station.
     *
     * @param order the order, required
     * @return true for PENDING up to READY_FOR_PICKUP, false for a final status
     */
    public static boolean isInProgress(@NonNull Order order) {
        switch (Objects.requireNonNull(order, "order").getStatus()) {
            case PENDING:
            case ACCEPTED:
            case PREPARING:
            case OUT_FOR_DELIVERY:
            case READY_FOR_PICKUP:
                return true;
            case COMPLETED:
            case CANCELLED:
            case DECLINED:
            case VOIDED:
            default:
                return false;
        }
    }

    /**
     * Returns the latest order that is not final: the one shown on Home.
     *
     * @param orders the buyer's orders, required
     * @return the newest in-progress order, or null when there is none
     */
    @Nullable
    public static Order activeOrder(@NonNull List<Order> orders) {
        List<Order> active = inProgress(orders);
        return active.isEmpty() ? null : active.get(0);
    }

    /**
     * Returns the order that "Reorder last" repeats: the newest COMPLETED or CANCELLED order.
     *
     * @param orders the buyer's orders, required
     * @return the order, or null when there is none
     */
    @Nullable
    public static Order reorderCandidate(@NonNull List<Order> orders) {
        return sorted(orders).stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED
                        || o.getStatus() == OrderStatus.CANCELLED)
                .findFirst().orElse(null);
    }

    /**
     * Returns the in-progress orders, newest first.
     *
     * @param orders the buyer's orders, required
     * @return a new list
     */
    @NonNull
    public static List<Order> inProgress(@NonNull List<Order> orders) {
        List<Order> result = new ArrayList<>();
        for (Order order : sorted(orders)) {
            if (isInProgress(order)) {
                result.add(order);
            }
        }
        return List.copyOf(result);
    }

    /**
     * Returns the finished orders (completed, cancelled, declined, voided), newest first.
     *
     * @param orders the buyer's orders, required
     * @return a new list
     */
    @NonNull
    public static List<Order> past(@NonNull List<Order> orders) {
        List<Order> result = new ArrayList<>();
        for (Order order : sorted(orders)) {
            if (!isInProgress(order)) {
                result.add(order);
            }
        }
        return List.copyOf(result);
    }

    private static List<Order> sorted(List<Order> orders) {
        List<Order> copy = new ArrayList<>(Objects.requireNonNull(orders, "orders"));
        copy.sort(NEWEST_FIRST);
        return copy;
    }
}
