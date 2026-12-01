package com.h2ok.prannsss.app.ui.owner.customers;

/** What can be wrong in the add or edit customer form. */
public enum CustomerFormError {
    /** The name is empty. */
    NAME_REQUIRED,
    /** The name is longer than {@link CustomerFormViewModel#MAX_NAME_LENGTH}. */
    NAME_TOO_LONG,
    /** The mobile number was typed but is not a valid Philippine mobile number. */
    MOBILE_INVALID,
    /** The address is too long. */
    ADDRESS_TOO_LONG,
    /** The landmark is too long. */
    LANDMARK_TOO_LONG,
    /** Utang is on but the limit is empty or zero. */
    LIMIT_REQUIRED
}
