package com.h2ok.prannsss.app.ui.owner;

/** One-shot messages the station details screen shows in a Snackbar. */
public enum StationMessage {
    /** Weekly hours were saved. */
    HOURS_SAVED,
    /** The station name was saved. */
    NAME_SAVED,
    /** The contact number was saved. */
    PHONE_SAVED,
    /** The station was marked closed for today. */
    CLOSED_TODAY_ON,
    /** The closed-today override was removed. */
    CLOSED_TODAY_OFF,
    /** A save failed because the device is offline. */
    ERROR_NEEDS_INTERNET,
    /** A save failed for another reason. */
    ERROR_GENERIC
}
