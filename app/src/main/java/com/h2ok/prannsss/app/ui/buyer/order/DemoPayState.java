package com.h2ok.prannsss.app.ui.buyer.order;

/** Where the demo payment is. */
public enum DemoPayState {
    /** Waiting for the buyer to tap Pay. */
    IDLE,
    /** The fake payment is "processing". */
    PROCESSING,
    /** The fake payment went through. */
    SUCCESS,
    /** The fake payment failed (only when the debug switch asks for it). */
    FAILED
}
