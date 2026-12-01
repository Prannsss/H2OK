package com.h2ok.prannsss.app.domain.model;

/** Kind of container ledger entry. */
public enum ContainerEntryType {

    /** The station lent gallons to a customer and took a deposit. */
    LEND,
    /** The customer gave gallons back and the deposit is refunded. Also used when a void undoes a lend. */
    RETURN
}
