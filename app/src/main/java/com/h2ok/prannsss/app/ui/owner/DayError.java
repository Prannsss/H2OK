package com.h2ok.prannsss.app.ui.owner;

/** Why one day of the weekly hours editor cannot be saved. */
public enum DayError {
    /** The closing time is not after the opening time. */
    CLOSE_NOT_AFTER_OPEN,
    /** The break ends at or before it starts. */
    BREAK_END_NOT_AFTER_START,
    /** The break is not inside the opening hours. */
    BREAK_OUTSIDE_HOURS
}
