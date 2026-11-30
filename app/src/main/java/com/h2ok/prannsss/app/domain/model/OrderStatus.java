package com.h2ok.prannsss.app.domain.model;

/** Where an order is in its life (spec section 5). Walk-in sales are created directly as COMPLETED. */
public enum OrderStatus {

    /** Sent by the buyer, waiting for the station. */
    PENDING,
    /** The station said yes. */
    ACCEPTED,
    /** Gallons are being filled. */
    PREPARING,
    /** A delivery or fetch order is on its way. */
    OUT_FOR_DELIVERY,
    /** A pickup order is ready at the station. */
    READY_FOR_PICKUP,
    /** Done and paid (or put on credit). */
    COMPLETED,
    /** The buyer cancelled while still PENDING. */
    CANCELLED,
    /** The owner declined the order, with a reason. */
    DECLINED,
    /** The owner voided a completed order, with a reason. */
    VOIDED
}
