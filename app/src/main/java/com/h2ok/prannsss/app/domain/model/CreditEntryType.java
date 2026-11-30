package com.h2ok.prannsss.app.domain.model;

/** The kind of a utang ledger entry. */
public enum CreditEntryType {

    /** An utang sale: the customer owes more. The amount is positive. */
    CHARGE,
    /** The customer paid some utang back. The amount is negative. */
    PAYMENT,
    /** A correction, for example reversing a voided sale. The amount is signed, never zero. */
    ADJUST
}
