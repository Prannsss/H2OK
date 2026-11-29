package com.h2ok.prannsss.app.ui.buyer;

/** Why a profile field value was rejected. */
public enum ProfileFieldError {
    /** The name is blank. */
    NAME_EMPTY,
    /** The name is longer than the allowed length. */
    NAME_TOO_LONG,
    /** The mobile number is blank. */
    MOBILE_REQUIRED,
    /** The mobile number is not a Philippine mobile number. */
    MOBILE_INVALID
}
