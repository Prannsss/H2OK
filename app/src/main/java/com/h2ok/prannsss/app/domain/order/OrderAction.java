package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

/**
 * Something the owner can do to an order, each moving it to one target status. The UI maps an action
 * to a button label (strings live in resources); the domain only says what it does and what it needs.
 */
public enum OrderAction {

    /** PENDING to ACCEPTED. */
    ACCEPT(OrderStatus.ACCEPTED, RequiredInput.NONE, false, false),
    /** PENDING to DECLINED; needs a reason. */
    DECLINE(OrderStatus.DECLINED, RequiredInput.DECLINE_REASON, true, true),
    /** ACCEPTED to PREPARING. */
    START_PREPARING(OrderStatus.PREPARING, RequiredInput.NONE, false, false),
    /** PREPARING to OUT_FOR_DELIVERY (delivery and Fetch &amp; Refill). */
    OUT_FOR_DELIVERY(OrderStatus.OUT_FOR_DELIVERY, RequiredInput.NONE, false, false),
    /** PREPARING to READY_FOR_PICKUP (pickup). */
    READY_FOR_PICKUP(OrderStatus.READY_FOR_PICKUP, RequiredInput.NONE, false, false),
    /** OUT_FOR_DELIVERY or READY_FOR_PICKUP to COMPLETED; settles the payment. */
    COMPLETE(OrderStatus.COMPLETED, RequiredInput.SETTLEMENT, true, false),
    /** COMPLETED to VOIDED; needs a reason. */
    VOID(OrderStatus.VOIDED, RequiredInput.VOID_REASON, true, true);

    private final OrderStatus target;
    private final RequiredInput input;
    private final boolean needsConfirmation;
    private final boolean destructive;

    OrderAction(OrderStatus target, RequiredInput input, boolean needsConfirmation, boolean destructive) {
        this.target = target;
        this.input = input;
        this.needsConfirmation = needsConfirmation;
        this.destructive = destructive;
    }

    /**
     * Returns the status the order has after the action.
     *
     * @return the target status
     */
    @NonNull
    public OrderStatus getTarget() {
        return target;
    }

    /**
     * Returns the extra input the action needs.
     *
     * @return the input kind, NONE for a plain tap
     */
    @NonNull
    public RequiredInput getRequiredInput() {
        return input;
    }

    /**
     * Tells whether the action must ask "Are you sure you want to...?" through the shared confirm
     * dialog first: payments (complete), declines and voids.
     *
     * @return true when a confirmation is required
     */
    public boolean needsConfirmation() {
        return needsConfirmation;
    }

    /**
     * Tells whether the action is destructive and its button uses the error color.
     *
     * @return true for decline and void
     */
    public boolean isDestructive() {
        return destructive;
    }
}
