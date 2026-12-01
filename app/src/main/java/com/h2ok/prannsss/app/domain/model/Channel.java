package com.h2ok.prannsss.app.domain.model;

/** Where an order came from. */
public enum Channel {

    /** Placed by a buyer in the app. */
    APP,
    /** Sold at the counter by the owner. */
    WALK_IN,
    /** Created by a repeating schedule. */
    SCHEDULE;

    /**
     * Tells whether a buyer owns orders of this channel: APP and SCHEDULE orders carry a buyer, an
     * address (unless pickup), a slot and a customer, appear in the owner's queue and follow the
     * owner's handling flow. Walk-in sales do not.
     *
     * @return true for {@link #APP} and {@link #SCHEDULE}
     */
    public boolean isBuyerOrder() {
        return this == APP || this == SCHEDULE;
    }
}
