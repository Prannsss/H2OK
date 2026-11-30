package com.h2ok.prannsss.app.domain.model;

/** Why the owner voided a sale. {@link #OTHER} needs a written note. */
public enum VoidReason {

    /** The wrong item was charged. */
    WRONG_ITEM(false),
    /** The wrong amount was charged. */
    WRONG_AMOUNT(false),
    /** The customer gave the goods back. */
    CUSTOMER_RETURNED(false),
    /** Anything else; a note is required. */
    OTHER(true);

    private final boolean requiresNote;

    VoidReason(boolean requiresNote) {
        this.requiresNote = requiresNote;
    }

    /**
     * Tells whether a non-blank note must accompany this reason.
     *
     * @return true for {@link #OTHER}
     */
    public boolean requiresNote() {
        return requiresNote;
    }
}
