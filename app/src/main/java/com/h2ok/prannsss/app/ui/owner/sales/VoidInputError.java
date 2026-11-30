package com.h2ok.prannsss.app.ui.owner.sales;

/** What can be wrong with a void request. */
public enum VoidInputError {
    /** No reason was chosen. */
    REASON_REQUIRED,
    /** The reason is Other and no note was written. */
    NOTE_REQUIRED,
    /** The note is longer than {@link SaleReceiptViewModel#MAX_NOTE_LENGTH}. */
    NOTE_TOO_LONG,
    /** The sale is not completed (already voided) or is not loaded, so it cannot be voided. */
    NOT_VOIDABLE
}
