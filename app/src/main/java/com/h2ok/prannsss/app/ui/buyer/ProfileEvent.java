package com.h2ok.prannsss.app.ui.buyer;

/** One-time things the Profile screen should tell the person or do. */
public enum ProfileEvent {
    /** A change needs internet and the device is offline. */
    OFFLINE,
    /** A change failed for another reason. */
    GENERIC_ERROR,
    /** Deleting the account needs a fresh sign-in first. */
    RECENT_LOGIN_REQUIRED,
    /** The person signed out; restart routing. */
    SIGNED_OUT,
    /** The account was deleted; restart routing. */
    ACCOUNT_DELETED
}
