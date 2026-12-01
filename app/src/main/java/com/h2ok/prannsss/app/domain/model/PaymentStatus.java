package com.h2ok.prannsss.app.domain.model;

/** Whether an order has been paid. Separate from {@link OrderStatus}. */
public enum PaymentStatus {

    /** Nothing has been paid yet. */
    UNPAID,
    /** Paid in full (cash or demo e-wallet). */
    PAID,
    /** Charged to the customer's utang (credit) balance. */
    ON_CREDIT,
    /**
     * A demo e-wallet payment is held but not yet taken: the order was created with it (scheduled
     * orders) and it goes through, becoming PAID, only when the owner completes the order. Only for
     * GCash/Maya orders with a reference, in a status that is not final.
     */
    PROCESSING,
    /**
     * A held demo e-wallet payment that was released because the order was cancelled or declined
     * before completion. It never reached the station. Only for GCash/Maya orders that are CANCELLED
     * or DECLINED.
     */
    REFUNDED
}
