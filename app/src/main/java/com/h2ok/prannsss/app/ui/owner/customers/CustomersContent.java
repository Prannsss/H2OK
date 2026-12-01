package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/** What a customer list shows: the rows and the total utang with the number of customers who owe. */
public final class CustomersContent {

    private final List<CustomerRow> rows;
    private final long totalUtangCentavos;
    private final int owingCount;

    /**
     * Creates the content.
     *
     * @param rows the rows to list, copied
     * @param totalUtangCentavos all utang owed, over every customer and not only the listed ones
     * @param owingCount how many customers owe
     */
    public CustomersContent(@NonNull List<CustomerRow> rows, long totalUtangCentavos, int owingCount) {
        this.rows = List.copyOf(Objects.requireNonNull(rows, "rows"));
        this.totalUtangCentavos = totalUtangCentavos;
        this.owingCount = owingCount;
    }

    /** Returns the rows to list. */
    @NonNull
    public List<CustomerRow> getRows() {
        return rows;
    }

    /** Returns the utang owed by all customers. */
    public long getTotalUtangCentavos() {
        return totalUtangCentavos;
    }

    /** Returns how many customers owe utang. */
    public int getOwingCount() {
        return owingCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CustomersContent)) {
            return false;
        }
        CustomersContent other = (CustomersContent) o;
        return totalUtangCentavos == other.totalUtangCentavos && owingCount == other.owingCount
                && rows.equals(other.rows);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rows, totalUtangCentavos, owingCount);
    }

    @NonNull
    @Override
    public String toString() {
        return "CustomersContent{" + rows.size() + " rows, utang " + totalUtangCentavos + " from "
                + owingCount + '}';
    }
}
