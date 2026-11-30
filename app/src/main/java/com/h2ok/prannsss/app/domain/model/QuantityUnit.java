package com.h2ok.prannsss.app.domain.model;

/** The unit an inventory item is counted in. */
public enum QuantityUnit {

    /** Liters of water. */
    LITERS("L"),
    /** Countable pieces, such as caps or seals. */
    PIECES("pcs");

    private final String symbol;

    QuantityUnit(String symbol) {
        this.symbol = symbol;
    }

    /**
     * Returns the short symbol shown next to amounts.
     *
     * @return for example {@code L} or {@code pcs}
     */
    public String getSymbol() {
        return symbol;
    }
}
