package com.h2ok.prannsss.app.domain.schedule;

/**
 * What is wrong with a {@link ScheduleDraft} in the editor. The UI maps each value to a message
 * next to the field; {@link ScheduleDraft#validate} returns them in screen order.
 */
public enum ScheduleDraftError {

    /** No containers or add-ons chosen. */
    NO_ITEMS,
    /** More than {@code Cart.MAX_LINES} different products. */
    TOO_MANY_LINES,
    /** Containers are chosen but no water type. */
    MISSING_WATER_TYPE,
    /** A size and water type, or an add-on, is not offered now. */
    ITEM_NOT_OFFERED,
    /** The fulfilment is PICKUP; schedules are Delivery or Fetch and Refill only. */
    PICKUP_NOT_ALLOWED,
    /** No address chosen. */
    MISSING_ADDRESS,
    /** No time window chosen. */
    MISSING_SLOT,
    /** The window is not one of the station's daily slots. */
    SLOT_NOT_OFFERED,
    /** No weekday chosen. */
    NO_DAYS,
    /** No start date chosen. */
    MISSING_START_DATE,
    /** The start date of a new schedule is before today. */
    START_IN_PAST
}
