package com.h2ok.prannsss.app.domain.model;

/** Whether an order has been paid. Separate from {@link OrderStatus}. */
public enum PaymentStatus {

    /** Nothing has been paid yet. */
    UNPAID,
    /** Paid in full (cash or demo e-wallet). */
    PAID,
    /** Charged to the customer's utang (credit) balance. */
    ON_CREDIT
}
