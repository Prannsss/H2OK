package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * The stable system-notification id of an owner's "New order" alert. The in-app alert, the owner live
 * service and the push message all use it, so one order never shows twice: a later post for the same
 * order replaces the earlier one.
 */
public final class OrderNotificationIds {

    private static final String OWNER_ORDER_PREFIX = "order:";

    private OrderNotificationIds() {
    }

    /**
     * Returns the notification id of the owner's alert about one order.
     *
     * @param orderId the order id, required
     * @return the same id for the same order, on every call and in every process
     */
    public static int forOwnerOrder(@NonNull String orderId) {
        return (OWNER_ORDER_PREFIX + Objects.requireNonNull(orderId, "orderId")).hashCode();
    }
}
