package com.h2ok.prannsss.app.ui.buyer.schedules;

/** A short note after something happened on the Schedules tab. */
public enum SchedulesMessage {
    /** The change needs a connection. */
    NEEDS_INTERNET,
    /** A schedule was paused. */
    PAUSED,
    /** A schedule was turned back on. */
    RESUMED,
    /** A delivery was skipped. */
    SKIPPED,
    /** A skip was undone. */
    SKIP_UNDONE,
    /** There is no delivery left to skip. */
    NOTHING_TO_SKIP,
    /** A schedule was deleted. */
    DELETED,
    /** The change could not be saved. */
    FAILED
}
