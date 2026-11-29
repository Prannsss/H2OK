package com.h2ok.prannsss.app.domain.model;

/** The kind of a stock change. */
public enum StockMovementType {

    /** Stock received from a supplier. */
    IN,
    /** A manual correction with a reason. */
    ADJUST,
    /** Stock used by a sale. */
    SALE,
    /** Stock put back when a sale is voided. */
    VOID_REVERSAL
}
