package com.h2ok.prannsss.app.ui.buyer.order;

/** The three steps of a new order, in the order the buyer walks through them. */
public enum OrderStep {
    /** Choose sizes, water type and add-ons. */
    WHAT,
    /** Choose pickup, delivery or fetch and refill, with address and slot. */
    HOW,
    /** Choose how to pay and review the order. */
    PAY;

    /**
     * Returns the 1-based number shown in the step header.
     *
     * @return 1, 2 or 3
     */
    public int number() {
        return ordinal() + 1;
    }
}
