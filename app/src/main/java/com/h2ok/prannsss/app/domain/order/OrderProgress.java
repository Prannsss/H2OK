package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Turns an order into the steps of its tracking timeline. The happy path is PENDING, ACCEPTED,
 * PREPARING, OUT_FOR_DELIVERY (READY_FOR_PICKUP for pickup) and COMPLETED. A cancelled, declined
 * or voided order shows the steps it reached and then the way it ended. No Android dependencies.
 */
public final class OrderProgress {

    private static final int PERCENT = 100;

    /** Progress of one step. */
    public enum State {
        /** Reached and left behind. */
        DONE,
        /** Where the order is now. */
        CURRENT,
        /** Not reached yet. */
        UPCOMING
    }

    /** One immutable step of the timeline. */
    public static final class Step {
        private final OrderStatus status;
        private final Instant at;
        private final State state;

        private Step(OrderStatus status, @Nullable Instant at, State state) {
            this.status = status;
            this.at = at;
            this.state = state;
        }

        /**
         * Returns the status this step stands for.
         *
         * @return the status
         */
        @NonNull
        public OrderStatus getStatus() {
            return status;
        }

        /**
         * Returns when the order reached this status.
         *
         * @return the moment, or null when it was not reached or not recorded
         */
        @Nullable
        public Instant getAt() {
            return at;
        }

        /**
         * Returns the progress of this step.
         *
         * @return the state
         */
        @NonNull
        public State getState() {
            return state;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Step)) {
                return false;
            }
            Step other = (Step) o;
            return status == other.status && state == other.state && Objects.equals(at, other.at);
        }

        @Override
        public int hashCode() {
            return Objects.hash(status, at, state);
        }

        @Override
        public String toString() {
            return "Step{" + status + " " + state + " " + at + '}';
        }
    }

    private OrderProgress() {
    }

    /**
     * Returns the statuses of the happy path for a way of receiving the order.
     *
     * @param fulfilment how the order reaches the buyer, required
     * @return the statuses in order, ending with COMPLETED
     */
    @NonNull
    public static List<OrderStatus> flow(@NonNull Fulfilment fulfilment) {
        OrderStatus handover = Objects.requireNonNull(fulfilment, "fulfilment") == Fulfilment.PICKUP
                ? OrderStatus.READY_FOR_PICKUP : OrderStatus.OUT_FOR_DELIVERY;
        return List.of(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING, handover,
                OrderStatus.COMPLETED);
    }

    /**
     * Builds the timeline of an order. Exactly one step is CURRENT: the order's own status.
     *
     * @param order the order, required
     * @return the steps in display order
     */
    @NonNull
    public static List<Step> steps(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        List<OrderStatus> flow = flow(order.getFulfilment());
        OrderStatus status = order.getStatus();
        List<Step> steps = new ArrayList<>();
        int flowIndex = flow.indexOf(status);
        if (flowIndex >= 0) {
            for (int i = 0; i < flow.size(); i++) {
                steps.add(new Step(flow.get(i), reachedAt(order, flow.get(i), i <= flowIndex),
                        stateAt(i, flowIndex)));
            }
            return List.copyOf(steps);
        }
        // CANCELLED, DECLINED or VOIDED: the steps it reached, then how it ended.
        boolean voided = status == OrderStatus.VOIDED;
        for (OrderStatus step : flow) {
            Instant at = reachedAt(order, step, true);
            if (voided || at != null) {
                steps.add(new Step(step, at, State.DONE));
            }
        }
        steps.add(new Step(status, endedAt(order), State.CURRENT));
        return List.copyOf(steps);
    }

    /**
     * Returns how far along an order is, for a progress bar.
     *
     * @param order the order, required
     * @return 0 to 100: the share of the happy path reached, 100 for a final status
     */
    public static int percent(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        List<OrderStatus> flow = flow(order.getFulfilment());
        int index = flow.indexOf(order.getStatus());
        if (index < 0) {
            return PERCENT;
        }
        return (index + 1) * PERCENT / flow.size();
    }

    private static State stateAt(int index, int currentIndex) {
        if (index < currentIndex) {
            return State.DONE;
        }
        return index == currentIndex ? State.CURRENT : State.UPCOMING;
    }

    @Nullable
    private static Instant reachedAt(Order order, OrderStatus status, boolean reached) {
        for (StatusChange change : order.getStatusHistory()) {
            if (change.getStatus() == status) {
                return change.getAt();
            }
        }
        if (reached && status == OrderStatus.PENDING) {
            return order.getCreatedAt();
        }
        return null;
    }

    @Nullable
    private static Instant endedAt(Order order) {
        for (StatusChange change : order.getStatusHistory()) {
            if (change.getStatus() == order.getStatus()) {
                return change.getAt();
            }
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return order.getCancelledAt();
        }
        if (order.getStatus() == OrderStatus.VOIDED) {
            return order.getVoidedAt();
        }
        return null;
    }
}
