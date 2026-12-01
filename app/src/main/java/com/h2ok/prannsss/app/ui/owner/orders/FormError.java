package com.h2ok.prannsss.app.ui.owner.orders;

/** What can be wrong with a decline, void or rider note form. */
public enum FormError {
    /** No reason was chosen. */
    REASON_REQUIRED,
    /** The reason is Other and no note was written. */
    NOTE_REQUIRED,
    /** The note is longer than allowed. */
    NOTE_TOO_LONG,
    /** The order is not in a status where this action is allowed, or is not loaded. */
    NOT_ALLOWED
}
