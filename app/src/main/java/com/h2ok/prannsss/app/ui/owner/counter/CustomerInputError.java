package com.h2ok.prannsss.app.ui.owner.counter;

/** What is wrong with the new-customer form. */
public enum CustomerInputError {
    /** The name is empty. */
    NAME_REQUIRED,
    /** The name is longer than the allowed length. */
    NAME_TOO_LONG,
    /** The mobile number is not a Philippine mobile number. */
    MOBILE_INVALID,
    /** The credit limit is not a peso amount. */
    LIMIT_INVALID
}
