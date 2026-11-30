package com.h2ok.prannsss.app.ui.buyer.order;

/** One-shot notes from the new-order screen, shown in a Snackbar. */
public enum NewOrderMessage {
    /** Ordering needs a connection and the device is offline. */
    NEEDS_INTERNET,
    /** The chosen time slot can no longer be booked; the buyer picks another. */
    SLOT_TAKEN,
    /** The order does not fit the buyer's remaining utang limit. */
    CREDIT_REFUSED,
    /** The order has changed (a product is gone); the buyer checks it again. */
    ORDER_CHANGED,
    /** The order to reorder could not be loaded; the buyer starts a new one. */
    REORDER_UNAVAILABLE,
    /** The order could not be sent for another reason. */
    PLACE_FAILED
}
