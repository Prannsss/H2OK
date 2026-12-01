package com.h2ok.prannsss.app.domain.order;

/** The extra input an {@link OrderAction} needs before it can run. */
public enum RequiredInput {

    /** Nothing more: one tap (after the confirmation, where the action asks for one). */
    NONE,
    /** A {@code DeclineReason} and, for OTHER, a note. */
    DECLINE_REASON,
    /** A {@code Settlement}: cash collected (optional cash received), utang or already paid. */
    SETTLEMENT,
    /** A {@code VoidReason} and, for OTHER, a note. */
    VOID_REASON
}
