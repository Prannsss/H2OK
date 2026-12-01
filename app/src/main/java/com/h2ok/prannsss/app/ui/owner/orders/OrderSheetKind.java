package com.h2ok.prannsss.app.ui.owner.orders;

/** The bottom sheets the owner's order screens can open. */
public enum OrderSheetKind {
    /** Choose a reason to decline a PENDING order. */
    DECLINE,
    /** Settle the payment and complete the order. */
    COMPLETE,
    /** Choose a reason to void a completed order. */
    VOID,
    /** Add or change the rider note. */
    RIDER_NOTE,
    /** Optional rider note right before the order goes out for delivery. */
    DISPATCH_NOTE
}
