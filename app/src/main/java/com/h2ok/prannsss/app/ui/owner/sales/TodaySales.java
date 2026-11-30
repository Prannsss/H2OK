package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.DaySalesSummary;
import com.h2ok.prannsss.app.domain.model.Order;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** What the today's sales screen shows: the day's totals and the list of sales, newest first. */
public final class TodaySales {

    private final DaySalesSummary summary;
    private final List<SaleRowModel> rows;

    private TodaySales(DaySalesSummary summary, List<SaleRowModel> rows) {
        this.summary = summary;
        this.rows = rows;
    }

    /**
     * Builds the screen data from the day's orders.
     *
     * @param orders the day's orders, newest first, voided ones included
     * @return the totals and rows
     */
    @NonNull
    public static TodaySales of(@NonNull List<Order> orders) {
        Objects.requireNonNull(orders, "orders");
        List<SaleRowModel> rows = new ArrayList<>();
        for (Order order : orders) {
            rows.add(SaleRowModel.from(order));
        }
        return new TodaySales(DaySalesSummary.of(orders), List.copyOf(rows));
    }

    /**
     * Returns the totals of the day; voided sales are not counted.
     *
     * @return the summary
     */
    @NonNull
    public DaySalesSummary getSummary() {
        return summary;
    }

    /**
     * Returns every sale of the day, voided ones included.
     *
     * @return an unmodifiable list, newest first
     */
    @NonNull
    public List<SaleRowModel> getRows() {
        return rows;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TodaySales)) {
            return false;
        }
        TodaySales other = (TodaySales) o;
        return summary.equals(other.summary) && rows.equals(other.rows);
    }

    @Override
    public int hashCode() {
        return Objects.hash(summary, rows);
    }

    @NonNull
    @Override
    public String toString() {
        return "TodaySales{" + summary + ", rows=" + rows.size() + '}';
    }
}
