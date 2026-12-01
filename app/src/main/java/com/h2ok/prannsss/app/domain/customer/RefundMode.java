package com.h2ok.prannsss.app.domain.customer;

/** How a gallon deposit is refunded when gallons come back (plan decision D2). */
public enum RefundMode {
    /** The owner hands the refund back in cash (the default). */
    CASH_BACK,
    /** The refund is taken off what the customer owes, up to the balance; any rest is cash back. */
    OFF_UTANG
}
