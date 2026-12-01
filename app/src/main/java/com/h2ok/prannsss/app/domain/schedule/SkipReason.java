package com.h2ok.prannsss.app.domain.schedule;

/** Why a delivery that should have happened is not created. The buyer gets an inbox note for each. */
public enum SkipReason {

    /** The station is closed that day (weekly hours or the closed-today override). */
    STATION_CLOSED,
    /** The schedule's window is not inside that day's opening hours or overlaps the break. */
    OUTSIDE_HOURS,
    /** The schedule's window is no longer one of the station's delivery slots. */
    SLOT_REMOVED,
    /** An item (size and water type, or an add-on) is no longer offered. */
    NOT_OFFERED,
    /** Today's occurrence was never created and its window has started (or starts too soon). */
    WINDOW_MISSED,
    /** The buyer's customer record could not be found, so no order can be built. */
    CUSTOMER_MISSING
}
