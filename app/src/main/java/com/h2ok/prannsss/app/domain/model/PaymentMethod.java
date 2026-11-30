package com.h2ok.prannsss.app.domain.model;

/** How an order is paid. GCash and Maya are demo only: no real money moves. */
public enum PaymentMethod {

    /** Physical cash. */
    CASH,
    /** Demo GCash payment. */
    GCASH,
    /** Demo Maya payment. */
    MAYA,
    /** Utang: charged to the customer's credit balance. */
    UTANG;

    /**
     * Tells whether this is a demo e-wallet payment.
     *
     * @return true for GCash and Maya
     */
    public boolean isDemo() {
        return this == GCASH || this == MAYA;
    }
}
