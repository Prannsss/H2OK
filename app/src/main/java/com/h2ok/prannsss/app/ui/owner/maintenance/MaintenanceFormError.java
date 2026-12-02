package com.h2ok.prannsss.app.ui.owner.maintenance;

/** A problem with one field of the add or edit task sheet; each belongs under its own field. */
public enum MaintenanceFormError {
    /** The name is empty. */
    NAME_REQUIRED,
    /** The name is longer than the limit. */
    NAME_TOO_LONG,
    /** The interval is empty. */
    INTERVAL_REQUIRED,
    /** The interval is not a whole number from 1 to 365. */
    INTERVAL_OUT_OF_RANGE,
    /** The note is longer than the limit. */
    NOTE_TOO_LONG
}
