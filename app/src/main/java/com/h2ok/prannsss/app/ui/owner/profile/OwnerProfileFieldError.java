package com.h2ok.prannsss.app.ui.owner.profile;

/** Why a profile field could not be saved right now. */
public enum OwnerProfileFieldError {
    /** The name is blank. */
    NAME_EMPTY,
    /** The name is longer than the allowed length. */
    NAME_TOO_LONG,
    /** The mobile number is not a Philippine mobile number. */
    MOBILE_INVALID,
    /** There is no internet, so nothing was saved and the typed text is kept. */
    OFFLINE
}
