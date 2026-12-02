package com.h2ok.prannsss.app.ui.owner.expenses;

/** One-shot results of the Expenses screen that the window shows as a message. */
public enum ExpenseMessage {
    /** A new expense was saved. */
    ADDED,
    /** An existing expense was changed. */
    SAVED,
    /** An expense was deleted. */
    DELETED,
    /** An automatic stock purchase line was tapped; it is edited in Inventory. */
    AUTOMATIC,
    /** The write needs the internet. */
    NEEDS_INTERNET,
    /** The expense is gone. */
    NOT_FOUND,
    /** Anything else went wrong. */
    FAILED
}
