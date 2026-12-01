package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.Objects;

/** The filter chips of the Customers tab. */
public enum CustomerFilter {
    /** Every customer. */
    ALL,
    /** Customers who owe utang. */
    OWES_UTANG,
    /** Customers who hold station gallons. */
    HOLDS_GALLONS,
    /** Customers with an app account. */
    APP_BUYERS;

    /**
     * Tells whether a customer passes the filter.
     *
     * @param customer the customer, required
     * @return true when the customer belongs in the filtered list
     */
    public boolean accepts(@NonNull Customer customer) {
        Objects.requireNonNull(customer, "customer");
        switch (this) {
            case OWES_UTANG:
                return customer.getBalanceCentavos() > 0L;
            case HOLDS_GALLONS:
                return customer.getGallonsHeld() > 0;
            case APP_BUYERS:
                return customer.isAppBuyer();
            case ALL:
            default:
                return true;
        }
    }
}
