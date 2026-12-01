package com.h2ok.prannsss.app.domain.model;

/** Why the owner changed what a customer owes by hand (plan decision D7). */
public enum CreditAdjustReason {
    /** A mistake in an earlier entry is being fixed. */
    CORRECTION,
    /** The owner forgives part or all of the utang. */
    FORGIVEN,
    /** The customer returned something that was bought on utang. */
    RETURNED_ITEM,
    /** Any other reason; a note is required. */
    OTHER
}
