package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Role;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The order lifecycle of spec section 5 as rules: which statuses an order may move to, for which
 * actor, and which single action the owner sees as the primary one. Mirrors the Firestore Security
 * Rules, which enforce the same moves on the server. Pure and stateless.
 *
 * <pre>
 * PENDING -&gt; ACCEPTED -&gt; PREPARING -&gt; OUT_FOR_DELIVERY (delivery, fetch) or READY_FOR_PICKUP (pickup)
 *         -&gt; COMPLETED -&gt; VOIDED
 * PENDING -&gt; DECLINED (owner)      PENDING -&gt; CANCELLED (buyer)
 * </pre>
 *
 * Walk-in sales are created COMPLETED; the owner may only void them.
 */
public final class OrderTransitions {

    private static final List<OrderStatus> NONE = List.of();

    private OrderTransitions() {
    }

    /**
     * Returns the statuses the actor may move the order to now.
     *
     * @param order the order, required
     * @param actor OWNER or BUYER, required
     * @return the allowed next statuses, in display order (the primary one first), possibly empty
     */
    @NonNull
    public static List<OrderStatus> allowedNext(@NonNull Order order, @NonNull Role actor) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(actor, "actor");
        if (actor == Role.BUYER) {
            return order.getChannel() == Channel.APP && order.getStatus() == OrderStatus.PENDING
                    ? List.of(OrderStatus.CANCELLED) : NONE;
        }
        if (order.getStatus() == OrderStatus.COMPLETED) {
            return List.of(OrderStatus.VOIDED);
        }
        if (order.getChannel() != Channel.APP) {
            return NONE;
        }
        OrderStatus handover = handoverStatus(order.getFulfilment());
        switch (order.getStatus()) {
            case PENDING:
                return List.of(OrderStatus.ACCEPTED, OrderStatus.DECLINED);
            case ACCEPTED:
                return List.of(OrderStatus.PREPARING);
            case PREPARING:
                return List.of(handover);
            case OUT_FOR_DELIVERY:
            case READY_FOR_PICKUP:
                return order.getStatus() == handover ? List.of(OrderStatus.COMPLETED) : NONE;
            default:
                return NONE;
        }
    }

    /**
     * Tells whether the actor may move the order to the status now.
     *
     * @param order the order, required
     * @param actor OWNER or BUYER, required
     * @param next the wanted status, required
     * @return true when the move is allowed
     */
    public static boolean canMove(@NonNull Order order, @NonNull Role actor, @NonNull OrderStatus next) {
        return allowedNext(order, actor).contains(Objects.requireNonNull(next, "next"));
    }

    /**
     * Returns the status after PREPARING for a way of receiving the order.
     *
     * @param fulfilment how the order reaches the buyer, required
     * @return READY_FOR_PICKUP for pickup, OUT_FOR_DELIVERY for delivery and Fetch &amp; Refill
     */
    @NonNull
    public static OrderStatus handoverStatus(@NonNull Fulfilment fulfilment) {
        return Objects.requireNonNull(fulfilment, "fulfilment") == Fulfilment.PICKUP
                ? OrderStatus.READY_FOR_PICKUP : OrderStatus.OUT_FOR_DELIVERY;
    }

    /**
     * Tells whether a status is a plain one-tap step that {@code Order#advanced} can take: ACCEPTED,
     * PREPARING, OUT_FOR_DELIVERY or READY_FOR_PICKUP.
     *
     * @param status the status, required
     * @return false for statuses that need more input (COMPLETED, DECLINED, VOIDED) or are not owner
     *         steps
     */
    public static boolean isSimpleStep(@NonNull OrderStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case ACCEPTED:
            case PREPARING:
            case OUT_FOR_DELIVERY:
            case READY_FOR_PICKUP:
                return true;
            default:
                return false;
        }
    }

    /**
     * Returns the owner's one primary action for the order: Accept, Start preparing, Out for delivery
     * or Ready for pickup, then Complete.
     *
     * @param order the order, required
     * @return the action, or null when the order has none (finished, or a walk-in sale)
     */
    @Nullable
    public static OrderAction primaryAction(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        if (order.getChannel() != Channel.APP) {
            return null;
        }
        switch (order.getStatus()) {
            case PENDING:
                return OrderAction.ACCEPT;
            case ACCEPTED:
                return OrderAction.START_PREPARING;
            case PREPARING:
                return order.getFulfilment() == Fulfilment.PICKUP
                        ? OrderAction.READY_FOR_PICKUP : OrderAction.OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY:
            case READY_FOR_PICKUP:
                return canMove(order, Role.OWNER, OrderStatus.COMPLETED) ? OrderAction.COMPLETE : null;
            default:
                return null;
        }
    }

    /**
     * Returns the owner's other actions (the overflow menu): Decline while PENDING, Void once
     * COMPLETED.
     *
     * @param order the order, required
     * @return the actions, possibly empty
     */
    @NonNull
    public static List<OrderAction> secondaryActions(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        if (canMove(order, Role.OWNER, OrderStatus.DECLINED)) {
            return List.of(OrderAction.DECLINE);
        }
        if (canMove(order, Role.OWNER, OrderStatus.VOIDED)) {
            return List.of(OrderAction.VOID);
        }
        return List.of();
    }

    /**
     * Returns every action the owner can take now: the primary one first, then the secondary ones.
     *
     * @param order the order, required
     * @return the actions, possibly empty
     */
    @NonNull
    public static List<OrderAction> ownerActions(@NonNull Order order) {
        OrderAction primary = primaryAction(order);
        List<OrderAction> secondary = secondaryActions(order);
        if (primary == null) {
            return secondary;
        }
        List<OrderAction> all = new ArrayList<>();
        all.add(primary);
        all.addAll(secondary);
        return List.copyOf(all);
    }

    /**
     * Tells whether the owner may add or change the rider note: a delivered (delivery or Fetch &amp;
     * Refill) app order that is ACCEPTED, PREPARING or OUT_FOR_DELIVERY.
     *
     * @param order the order, required
     * @return true when the rider note can be edited
     */
    public static boolean canEditRiderNote(@NonNull Order order) {
        Objects.requireNonNull(order, "order");
        if (order.getChannel() != Channel.APP || order.getFulfilment() == Fulfilment.PICKUP) {
            return false;
        }
        OrderStatus status = order.getStatus();
        return status == OrderStatus.ACCEPTED || status == OrderStatus.PREPARING
                || status == OrderStatus.OUT_FOR_DELIVERY;
    }
}
