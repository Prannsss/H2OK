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
    VOIDED,
    /** "Your Thursday delivery is booked": a schedule created its order (Stage 6). */
    BOOKED,
    /** Booked, but as cash on delivery because the buyer's utang limit is used up. */
    BOOKED_CASH_FALLBACK,
    /** "Your Thursday delivery was skipped", with the reason; there is no order. */
    SKIPPED
}
