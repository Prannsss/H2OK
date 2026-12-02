package com.h2ok.prannsss.app.domain.model;

/** What an expense was for (plan decision D3). */
public enum ExpenseCategory {
    /** Stock-in costs; created automatically from stock movements, never picked by the owner. */
    STOCK_PURCHASES(false),
    /** Electricity bill. */
    ELECTRICITY(true),
    /** Water source (refill supply, delivery of raw water). */
    WATER_SOURCE(true),
    /** Rent. */
    RENT(true),
    /** Salaries and wages. */
    SALARIES(true),
    /** Fuel and delivery costs. */
    FUEL_DELIVERY(true),
    /** Repairs and maintenance. */
    REPAIRS_MAINTENANCE(true),
    /** Supplies. */
    SUPPLIES(true),
    /** Anything else; a note is required. */
    OTHER(true);

    private final boolean manual;

    ExpenseCategory(boolean manual) {
        this.manual = manual;
    }

    /**
     * Tells whether the owner can pick this category for an expense typed by hand.
     *
     * @return false only for {@link #STOCK_PURCHASES}
     */
    public boolean isManual() {
        return manual;
    }

    /**
     * Tells whether an expense of this category must have a note.
     *
     * @return true only for {@link #OTHER}
     */
    public boolean requiresNote() {
        return this == OTHER;
    }
}
