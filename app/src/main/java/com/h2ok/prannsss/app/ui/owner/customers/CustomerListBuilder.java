package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.CustomerSearch;
import com.h2ok.prannsss.app.domain.customer.LinkMatcher;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Builds what the Customers tab and the Utang ledger list from the observed customers. Pure Java. */
public final class CustomerListBuilder {

    private CustomerListBuilder() {
    }

    /**
     * Builds the Customers tab: linked walk-ins are hidden, the search and the filter apply, and
     * the total utang covers every visible customer.
     *
     * @param all every customer, including linked walk-ins
     * @param query what was typed in the search field, may be null
     * @param filter the chosen chip, required
     * @return the content
     */
    @NonNull
    public static CustomersContent customers(@NonNull List<Customer> all, @Nullable String query,
            @NonNull CustomerFilter filter) {
        Objects.requireNonNull(all, "all");
        Objects.requireNonNull(filter, "filter");
        List<CustomerRow> rows = new ArrayList<>();
        for (Customer customer : CustomerSearch.filter(all, query)) {
            if (filter.accepts(customer)) {
                rows.add(row(customer, all));
            }
        }
        return new CustomersContent(rows, totalOwed(all), owingCount(all));
    }

    /**
     * Builds the Utang ledger: customers who owe, the largest balance first.
     *
     * @param all every customer, including linked walk-ins
     * @return the content
     */
    @NonNull
    public static CustomersContent utangLedger(@NonNull List<Customer> all) {
        Objects.requireNonNull(all, "all");
        List<CustomerRow> rows = new ArrayList<>();
        for (Customer customer : CustomerSearch.visible(all)) {
            if (customer.getBalanceCentavos() > 0L) {
                rows.add(row(customer, all));
            }
        }
        rows.sort(Comparator.comparingLong((CustomerRow r) -> r.getCustomer().getBalanceCentavos())
                .reversed());
        return new CustomersContent(rows, totalOwed(all), owingCount(all));
    }

    /**
     * Adds up the utang of every visible customer.
     *
     * @param all every customer
     * @return centavos owed
     */
    public static long totalOwed(@NonNull List<Customer> all) {
        long total = 0L;
        for (Customer customer : CustomerSearch.visible(Objects.requireNonNull(all, "all"))) {
            total = Math.addExact(total, Math.max(0L, customer.getBalanceCentavos()));
        }
        return total;
    }

    /**
     * Counts the visible customers who owe.
     *
     * @param all every customer
     * @return the number of customers with a balance above zero
     */
    public static int owingCount(@NonNull List<Customer> all) {
        int count = 0;
        for (Customer customer : CustomerSearch.visible(Objects.requireNonNull(all, "all"))) {
            if (customer.getBalanceCentavos() > 0L) {
                count++;
            }
        }
        return count;
    }

    private static CustomerRow row(Customer customer, List<Customer> all) {
        return new CustomerRow(customer, !LinkMatcher.candidates(customer, all).isEmpty());
    }
}
