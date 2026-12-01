package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.List;
import java.util.Objects;

/**
 * Everything one customer action writes, built by the domain builders and saved by the repository
 * in one batch: the ledger entries and the customer before and after. The data layer applies the
 * deltas with increments and stores the new {@code owingSince} and {@code utangClosedAt} from
 * {@link #getAfter()}.
 */
public final class CustomerChange {

    private final Customer before;
    private final Customer after;
    private final List<CreditEntry> creditEntries;
    private final List<ContainerEntry> containerEntries;
    private final long cashBackCentavos;

    /**
     * Creates a change.
     *
     * @param before the customer as read, required
     * @param after the customer after the action, required, same id
     * @param creditEntries the utang ledger entries to write
     * @param containerEntries the gallon ledger entries to write
     * @param cashBackCentavos cash handed back to the customer, zero or more
     */
    CustomerChange(Customer before, Customer after, List<CreditEntry> creditEntries,
            List<ContainerEntry> containerEntries, long cashBackCentavos) {
        this.before = Objects.requireNonNull(before, "before");
        this.after = Objects.requireNonNull(after, "after");
        if (!before.getId().equals(after.getId())) {
            throw new IllegalArgumentException("before and after must be the same customer");
        }
        if (cashBackCentavos < 0) {
            throw new IllegalArgumentException("cashBackCentavos must be >= 0: " + cashBackCentavos);
        }
        this.creditEntries = List.copyOf(creditEntries);
        this.containerEntries = List.copyOf(containerEntries);
        this.cashBackCentavos = cashBackCentavos;
    }

    /**
     * Returns the customer id.
     *
     * @return the id
     */
    @NonNull
    public String getCustomerId() {
        return before.getId();
    }

    /**
     * Returns the customer as it was read.
     *
     * @return the customer before the action
     */
    @NonNull
    public Customer getBefore() {
        return before;
    }

    /**
     * Returns the customer after the action, with the new balance, gallons, deposit,
     * owing-since and closed time.
     *
     * @return the customer after the action
     */
    @NonNull
    public Customer getAfter() {
        return after;
    }

    /**
     * Returns the utang ledger entries to write.
     *
     * @return an unmodifiable list, possibly empty
     */
    @NonNull
    public List<CreditEntry> getCreditEntries() {
        return creditEntries;
    }

    /**
     * Returns the gallon ledger entries to write.
     *
     * @return an unmodifiable list, possibly empty
     */
    @NonNull
    public List<ContainerEntry> getContainerEntries() {
        return containerEntries;
    }

    /**
     * Returns the change to the balance (the sum of the credit entry amounts).
     *
     * @return signed centavos
     */
    public long getBalanceDeltaCentavos() {
        return Math.subtractExact(after.getBalanceCentavos(), before.getBalanceCentavos());
    }

    /**
     * Returns the change to the gallons held.
     *
     * @return gallons, negative for a return
     */
    public int getGallonsDelta() {
        return after.getGallonsHeld() - before.getGallonsHeld();
    }

    /**
     * Returns the change to the deposit held.
     *
     * @return signed centavos
     */
    public long getDepositDeltaCentavos() {
        return Math.subtractExact(after.getDepositHeldCentavos(), before.getDepositHeldCentavos());
    }

    /**
     * Returns the cash the owner hands back to the customer (the part of a deposit refund that was
     * not taken off the utang).
     *
     * @return centavos, zero when none
     */
    public long getCashBackCentavos() {
        return cashBackCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CustomerChange)) {
            return false;
        }
        CustomerChange other = (CustomerChange) o;
        return before.equals(other.before) && after.equals(other.after)
                && creditEntries.equals(other.creditEntries) && containerEntries.equals(other.containerEntries)
                && cashBackCentavos == other.cashBackCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(before, after, creditEntries, containerEntries, cashBackCentavos);
    }

    @Override
    public String toString() {
        return "CustomerChange{" + before.getId() + " balance " + getBalanceDeltaCentavos() + ", gallons "
                + getGallonsDelta() + ", deposit " + getDepositDeltaCentavos() + ", entries "
                + creditEntries.size() + "+" + containerEntries.size() + '}';
    }
}
