package com.h2ok.prannsss.app.ui.owner.expenses;

/** A problem with one field of the add or edit expense sheet; each belongs under its own field. */
public enum ExpenseFormError {
    /** No amount, or zero. */
    AMOUNT_REQUIRED,
    /** Above the largest amount. */
    AMOUNT_TOO_LARGE,
    /** No category chosen. */
    CATEGORY_REQUIRED,
    /** Category Other needs a note. */
    NOTE_REQUIRED,
    /** Note longer than the limit. */
    NOTE_TOO_LONG,
    /** A date after today. */
    DATE_IN_FUTURE
}
