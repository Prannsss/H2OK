package com.h2ok.prannsss.app.domain.model;

/** Why the owner adjusted stock by hand. Required for every {@link StockMovementType#ADJUST}. */
public enum AdjustReason {

    /** Stock was damaged. */
    DAMAGED,
    /** Stock was lost. */
    LOST,
    /** A physical count showed a different amount. */
    COUNT_CORRECTION,
    /** Any other reason, explained in the note. */
    OTHER
}
