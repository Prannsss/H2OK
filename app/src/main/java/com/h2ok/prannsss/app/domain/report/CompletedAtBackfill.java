package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import java.time.Instant;
import java.util.Objects;

/**
 * Works out the completion time of orders saved before {@code Order#getCompletedAt()} existed, so
 * reports and the one-time backfill agree. Utility class.
 */
public final class CompletedAtBackfill {

    private CompletedAtBackfill() {
    }

    /**
     * Returns the completion time to store for an older completed (or later voided) order that has
     * none: the COMPLETED entry of its status history, otherwise its creation time for a walk-in
     * sale, otherwise null.
     *
     * @param order the order, required
     * @return the time, or null when it cannot be known or the order never completed
     */
    @Nullable
    public static Instant backfillFor(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        if (order.getStatus() != OrderStatus.COMPLETED && order.getStatus() != OrderStatus.VOIDED) {
            return null;
        }
        Instant found = null;
        for (StatusChange change : order.getStatusHistory()) {
            if (change.getStatus() == OrderStatus.COMPLETED) {
                found = change.getAt();
            }
        }
        if (found != null) {
            return found;
        }
        return order.getChannel() == Channel.WALK_IN ? order.getCreatedAt() : null;
    }

    /**
     * Tells whether the order is COMPLETED (or VOIDED), lacks a completion time and one can be
     * worked out by {@link #backfillFor}.
     *
     * @param order the order, required
     * @return true when a backfill would set the time
     */
    public static boolean needsBackfill(@NonNull Order order) {
        return order.getCompletedAt() == null && backfillFor(order) != null;
    }

    /**
     * Returns the order's completion time: the stored one, else the backfill value.
     *
     * @param order the order, required
     * @return the time, or null when unknown
     */
    @Nullable
    public static Instant effectiveCompletedAt(@NonNull Order order) {
        Instant stored = Objects.requireNonNull(order, "order").getCompletedAt();
        return stored != null ? stored : backfillFor(order);
    }

    /**
     * Returns the order with its completion time filled in when it needs it.
     *
     * @param order the order, required
     * @return the same order when nothing is needed, otherwise a copy with {@code completedAt} set
     */
    @NonNull
    public static Order apply(@NonNull Order order) {
        if (!needsBackfill(order)) {
            return order;
        }
        return order.toBuilder().completedAt(backfillFor(order)).build();
    }
}
