package com.h2ok.prannsss.app.ui.owner.maintenance;

/** One-shot results of the Maintenance screen. */
public enum MaintenanceMessage {
    /** A new task was saved. */
    ADDED,
    /** A task was changed. */
    SAVED,
    /** A task was deleted. */
    DELETED,
    /** A task was marked done. */
    MARKED_DONE,
    /** The write needs the internet. */
    NEEDS_INTERNET,
    /** The task is gone. */
    NOT_FOUND,
    /** Anything else went wrong. */
    FAILED
}
