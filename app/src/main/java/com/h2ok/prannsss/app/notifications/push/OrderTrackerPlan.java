package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

import java.util.Objects;

/**
 * What the buyer's order tracker notification does for an order status: how far along the bar is and
 * which words go with it. Pure Java.
 *
 * <p>Steps: Accepted (1), Preparing (2), Out for delivery or Ready for pickup (3), Delivered (4).
 */
public final class OrderTrackerPlan {

    /** The number of steps of the progress bar. */
    public static final int TOTAL_STEPS = 4;

    /** What to do with the tracker. */
    public enum Action {
        /** Nothing: the order has not been accepted yet. */
        NONE,
        /** Show or update the tracker at a step. */
        TRACK,
        /** Show the final Delivered state; it removes itself soon. */
        FINISH,
        /** The order ended without a delivery: remove the tracker. */
        END
    }

    /** The words of a step. */
    public enum Label {
        /** The station accepted the order. */
        ACCEPTED,
        /** The order is being filled. */
        PREPARING,
        /** The order is on its way. */
        OUT_FOR_DELIVERY,
        /** The order waits at the station. */
        READY_FOR_PICKUP,
        /** The order is complete. */
        DELIVERED
    }

    private static final OrderTrackerPlan NONE = new OrderTrackerPlan(Action.NONE, 0, null);
    private static final OrderTrackerPlan END = new OrderTrackerPlan(Action.END, 0, null);

    private final Action action;
    private final int step;
    private final Label label;

    private OrderTrackerPlan(Action action, int step, Label label) {
        this.action = action;
        this.step = step;
        this.label = label;
    }

    /**
     * Maps a status to what the tracker should do.
     *
     * @param status the order status, required
     * @return the plan
     */
    @NonNull
    public static OrderTrackerPlan of(@NonNull OrderStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case ACCEPTED:
                return new OrderTrackerPlan(Action.TRACK, 1, Label.ACCEPTED);
            case PREPARING:
                return new OrderTrackerPlan(Action.TRACK, 2, Label.PREPARING);
            case OUT_FOR_DELIVERY:
                return new OrderTrackerPlan(Action.TRACK, 3, Label.OUT_FOR_DELIVERY);
            case READY_FOR_PICKUP:
                return new OrderTrackerPlan(Action.TRACK, 3, Label.READY_FOR_PICKUP);
            case COMPLETED:
                return new OrderTrackerPlan(Action.FINISH, TOTAL_STEPS, Label.DELIVERED);
            case DECLINED:
            case CANCELLED:
            case VOIDED:
                return END;
            case PENDING:
            default:
                return NONE;
        }
    }

    /**
     * Returns what to do.
     *
     * @return the action
     */
    @NonNull
    public Action getAction() {
        return action;
    }

    /**
     * Returns how many steps are done (0 when there is no bar).
     *
     * @return 0 to {@link #TOTAL_STEPS}
     */
    public int getStep() {
        return step;
    }

    /**
     * Returns the words of the step.
     *
     * @return the label, or null for {@link Action#NONE} and {@link Action#END}
     */
    @Nullable
    public Label getLabel() {
        return label;
    }
}
