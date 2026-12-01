package com.h2ok.prannsss.app.domain.model;

/** Why the owner declined an app order. The buyer sees the reason on the order and in the inbox. */
public enum DeclineReason {

    /** An item or the water is out of stock. */
    OUT_OF_STOCK(false),
    /** Nobody is available to deliver. */
    NO_RIDER(false),
    /** The address is outside the delivery area. */
    OUTSIDE_AREA(false),
    /** The station is closed. */
    STATION_CLOSED(false),
    /** Anything else; a note is required. */
    OTHER(true);

    private final boolean requiresNote;

    DeclineReason(boolean requiresNote) {
        this.requiresNote = requiresNote;
    }

    /**
     * Tells whether the owner must type a note with this reason.
     *
     * @return true for {@link #OTHER}
     */
    public boolean requiresNote() {
        return requiresNote;
    }
}
