package com.h2ok.prannsss.app.ui.owner.profile;

/** One-time messages for the owner Profile screen. */
public enum OwnerProfileEvent {
    /** A change was saved. */
    SAVED,
    /** A change failed because the device is offline. */
    OFFLINE,
    /** A change failed for another reason. */
    GENERIC_ERROR
}
