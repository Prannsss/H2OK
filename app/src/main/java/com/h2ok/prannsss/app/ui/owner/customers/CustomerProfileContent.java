package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;

import java.util.List;
import java.util.Objects;

/** Everything the customer profile shows. Immutable. */
public final class CustomerProfileContent {

    private final Customer customer;
    private final Customer samePerson;
    private final List<Order> recentOrders;
    private final long depositPerGallonCentavos;

    /**
     * Creates the content.
     *
     * @param customer the customer, required
     * @param samePerson the record that looks like the same person (an app buyer for a walk-in, a
     *         walk-in for a buyer), may be null
     * @param recentOrders the newest orders, copied
     * @param depositPerGallonCentavos the station deposit per gallon, or a negative number when
     *         the station settings are not loaded
     */
    public CustomerProfileContent(@NonNull Customer customer, @Nullable Customer samePerson,
            @NonNull List<Order> recentOrders, long depositPerGallonCentavos) {
        this.customer = Objects.requireNonNull(customer, "customer");
        this.samePerson = samePerson;
        this.recentOrders = List.copyOf(Objects.requireNonNull(recentOrders, "recentOrders"));
        this.depositPerGallonCentavos = depositPerGallonCentavos;
    }

    /** Returns the customer. */
    @NonNull
    public Customer getCustomer() {
        return customer;
    }

    /** Returns the matching record for the "Same person?" card, or null. */
    @Nullable
    public Customer getSamePerson() {
        return samePerson;
    }

    /** Returns the newest orders of the customer. */
    @NonNull
    public List<Order> getRecentOrders() {
        return recentOrders;
    }

    /** Returns the station deposit per gallon, negative when it is not known yet. */
    public long getDepositPerGallonCentavos() {
        return depositPerGallonCentavos;
    }

    /** Returns how close the customer is to the utang limit. */
    @NonNull
    public CreditStatus getStatus() {
        return CreditStatus.of(customer);
    }

    /** Tells whether the Close utang button shows: utang on, nothing owed and not closed yet. */
    public boolean canCloseUtang() {
        return customer.isCreditEnabled() && customer.getBalanceCentavos() == 0L
                && customer.getUtangClosedAt() == null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CustomerProfileContent)) {
            return false;
        }
        CustomerProfileContent other = (CustomerProfileContent) o;
        return depositPerGallonCentavos == other.depositPerGallonCentavos
                && customer.equals(other.customer) && Objects.equals(samePerson, other.samePerson)
                && recentOrders.equals(other.recentOrders);
    }

    @Override
    public int hashCode() {
        return Objects.hash(customer, samePerson, recentOrders, depositPerGallonCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "CustomerProfileContent{" + customer.getId() + ", same=" + samePerson + ", orders="
                + recentOrders.size() + '}';
    }
}
