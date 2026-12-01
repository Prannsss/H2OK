package com.h2ok.prannsss.app.domain.order;

/** Which buyer-facing message a status change produces. Each kind has its own title and body text. */
public enum NoticeKind {

    /** "Station said yes". */
    ACCEPTED,
    /** "Gallons being filled". */
    PREPARING,
    /** "On the way", with the rider note when there is one. */
    OUT_FOR_DELIVERY,
    /** "Ready at the station". */
    READY_FOR_PICKUP,
    /** "Delivered and paid" (delivery and Fetch &amp; Refill). */
    COMPLETED_DELIVERED,
    /** "Picked up and paid" (pickup). */
    COMPLETED_PICKED_UP,
    /** "Station couldn't take it", with the reason. */
    DECLINED,
    /** "Voided by the station". */
    VOIDED
}
