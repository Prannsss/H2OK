package com.h2ok.prannsss.app.ui.owner.catalog;

/** Why a catalog form field was rejected. */
public enum FieldError {
    /** A required text is blank. */
    EMPTY,
    /** A text is longer than the allowed length. */
    TOO_LONG,
    /** A number could not be read. */
    INVALID_NUMBER,
    /** A quantity has more than three decimals. */
    TOO_MANY_DECIMALS,
    /** A quantity must be above zero. */
    NOT_POSITIVE
}
