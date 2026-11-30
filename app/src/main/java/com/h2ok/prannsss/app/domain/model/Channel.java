package com.h2ok.prannsss.app.domain.model;

/** Where an order came from. */
public enum Channel {

    /** Placed by a buyer in the app. */
    APP,
    /** Sold at the counter by the owner. */
    WALK_IN,
    /** Created by a repeating schedule. */
    SCHEDULE
}
