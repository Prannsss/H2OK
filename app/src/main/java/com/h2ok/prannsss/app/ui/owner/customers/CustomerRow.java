package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.Objects;

/** One row of the Customers tab or the Utang ledger: what to show for a customer. Immutable. */
public final class CustomerRow {

    private final Customer customer;
    private final CreditStatus status;
    private final boolean samePersonCandidate;

    /**
     * Creates a row.
     *
     * @param customer the customer, required
     * @param samePersonCandidate true when a walk-in and an app buyer look like the same person
     */
    public CustomerRow(@NonNull Customer customer, boolean samePersonCandidate) {
        this.customer = Objects.requireNonNull(customer, "customer");
        this.status = CreditStatus.of(customer);
        this.samePersonCandidate = samePersonCandidate;
    }

    /** Returns the customer. */
    @NonNull
    public Customer getCustomer() {
        return customer;
    }

    /** Returns the customer id. */
    @NonNull
    public String getId() {
        return customer.getId();
    }

    /** Returns how close the customer is to the utang limit. */
    @NonNull
    public CreditStatus getStatus() {
        return status;
    }

    /** Returns true when the "Same person?" dot shows. */
    public boolean isSamePersonCandidate() {
        return samePersonCandidate;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CustomerRow)) {
            return false;
        }
        CustomerRow other = (CustomerRow) o;
        return samePersonCandidate == other.samePersonCandidate && customer.equals(other.customer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(customer, samePersonCandidate);
    }

    @NonNull
    @Override
    public String toString() {
        return "CustomerRow{" + customer.getId() + ", " + status + ", same=" + samePersonCandidate + '}';
    }
}
