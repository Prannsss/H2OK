package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Net result of a period: sales minus expenses. It is negative when more was spent than sold. Immutable. */
public final class NetResult {

    private final long salesCentavos;
    private final long expensesCentavos;

    private NetResult(long salesCentavos, long expensesCentavos) {
        this.salesCentavos = salesCentavos;
        this.expensesCentavos = expensesCentavos;
    }

    /**
     * Works out the net result.
     *
     * @param sales the sales of the period, required
     * @param expenses the expenses of the same period, required
     * @return the result
     */
    @NonNull
    public static NetResult of(@NonNull SalesReport sales, @NonNull ExpenseSummary expenses) {
        Objects.requireNonNull(sales, "sales");
        Objects.requireNonNull(expenses, "expenses");
        return new NetResult(sales.getTotalCentavos(), expenses.getTotalCentavos());
    }

    /**
     * Returns the sales total.
     *
     * @return centavos
     */
    public long getSalesCentavos() {
        return salesCentavos;
    }

    /**
     * Returns the expenses total.
     *
     * @return centavos
     */
    public long getExpensesCentavos() {
        return expensesCentavos;
    }

    /**
     * Returns sales minus expenses.
     *
     * @return centavos, negative for a loss
     */
    public long getNetCentavos() {
        return Math.subtractExact(salesCentavos, expensesCentavos);
    }

    /**
     * Tells whether more was spent than sold.
     *
     * @return true when the net is below zero
     */
    public boolean isLoss() {
        return getNetCentavos() < 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof NetResult)) {
            return false;
        }
        NetResult other = (NetResult) o;
        return salesCentavos == other.salesCentavos && expensesCentavos == other.expensesCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(salesCentavos, expensesCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "NetResult{sales=" + salesCentavos + ", expenses=" + expensesCentavos + ", net=" + getNetCentavos()
                + '}';
    }
}
