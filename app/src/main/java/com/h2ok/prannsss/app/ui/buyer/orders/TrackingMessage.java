package com.h2ok.prannsss.app.ui.buyer.orders;

/** One-shot messages the tracking screen shows in a Snackbar. */
public enum TrackingMessage {
    /** The order was cancelled. */
    ORDER_CANCELLED,
    /** The order could not be cancelled because the station already moved it on. */
    CANNOT_CANCEL,
    /** A cancel failed because the device is offline. */
    ERROR_NEEDS_INTERNET,
    /** A cancel failed for another reason. */
    ERROR_GENERIC
}
