package com.h2ok.prannsss.app.ui.owner.inventory;

/** Why a typed value in an inventory form was rejected. */
public enum InventoryInputError {

    /** The item name is blank. */
    NAME_EMPTY,
    /** The item name is longer than the limit. */
    NAME_TOO_LONG,
    /** The reorder level is not a valid amount for the unit. */
    REORDER_INVALID,
    /** The quantity is blank, not a number, or has decimals the unit cannot take. */
    QUANTITY_INVALID,
    /** The quantity is zero or negative. */
    QUANTITY_NOT_POSITIVE,
    /** No date was chosen. */
    DATE_MISSING,
    /** The chosen date is after today. */
    DATE_IN_FUTURE,
    /** The cost is not a valid peso amount. */
    COST_INVALID,
    /** No reason was chosen for an adjustment. */
    REASON_REQUIRED,
    /** The reason is Other and the note is empty. */
    NOTE_REQUIRED,
    /** The note is longer than the limit. */
    NOTE_TOO_LONG
}
