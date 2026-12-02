package com.h2ok.prannsss.app.notifications;

/** Where tapping a system notification leads. */
public enum AlertTarget {

    /** The buyer's tracking screen of one order. */
    BUYER_TRACKING,

    /** The buyer's Schedules tab (a reminder about a delivery whose order is not created yet). */
    BUYER_SCHEDULES,

    /** The owner's Orders tab. */
    OWNER_ORDERS,

    /** The owner's Inventory screen (a low-stock alert). */
    OWNER_INVENTORY,

    /** The owner's Maintenance screen (a maintenance reminder). */
    OWNER_MAINTENANCE
}
