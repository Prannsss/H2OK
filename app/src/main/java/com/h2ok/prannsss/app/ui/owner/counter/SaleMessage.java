package com.h2ok.prannsss.app.ui.owner.counter;

/** Why a sale could not be saved, in terms the owner understands. */
public enum SaleMessage {
    /** The cart is empty. */
    EMPTY_CART,
    /** An item in the cart is no longer offered. */
    NOT_OFFERED,
    /** The cash is less than the total. */
    NOT_ENOUGH_CASH,
    /** The customer's credit is turned off. */
    CREDIT_OFF,
    /** The sale would take the customer over the credit limit. */
    OVER_LIMIT,
    /** The sale could not be saved. */
    SAVE_FAILED
}
