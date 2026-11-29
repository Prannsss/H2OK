package com.h2ok.prannsss.app.ui.owner;

/** Why a station name or phone number was rejected. */
public enum InputError {
    /** The name is blank. */
    NAME_EMPTY,
    /** The name is longer than the limit. */
    NAME_TOO_LONG,
    /** The text is not a Philippine mobile number. */
    PHONE_INVALID
}
