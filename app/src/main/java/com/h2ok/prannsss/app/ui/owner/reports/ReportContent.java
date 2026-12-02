package com.h2ok.prannsss.app.ui.owner.reports;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.report.ExpenseSummary;
import com.h2ok.prannsss.app.domain.report.NetResult;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.domain.report.SalesReport;
import com.h2ok.prannsss.app.domain.report.UtangCollected;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What a report shows for one range. A part whose data could not be read is null and its source is
 * in {@link #getFailed()}. Immutable.
 */
public final class ReportContent {

    private final ReportRange range;
    private final SalesReport sales;
    private final UtangCollected utang;
    private final ExpenseSummary expenses;
    private final NetResult net;
    private final List<Order> orders;
    private final Set<ReportSource> failed;

    /**
     * Creates the content.
     *
     * @param range the range, required
     * @param sales the sales, null when {@link ReportSource#SALES} failed
     * @param utang the utang collected, null when {@link ReportSource#UTANG} failed
     * @param expenses the expenses, null when {@link ReportSource#EXPENSES} failed
     * @param net the net result, null unless sales and expenses are both known
     * @param orders completed and voided orders of the range, required
     * @param failed the sources that failed, required
     */
    public ReportContent(@NonNull ReportRange range, @Nullable SalesReport sales, @Nullable UtangCollected utang,
            @Nullable ExpenseSummary expenses, @Nullable NetResult net, @NonNull List<Order> orders,
            @NonNull Set<ReportSource> failed) {
        this.range = Objects.requireNonNull(range, "range");
        this.sales = sales;
        this.utang = utang;
        this.expenses = expenses;
        this.net = net;
        this.orders = List.copyOf(Objects.requireNonNull(orders, "orders"));
        Objects.requireNonNull(failed, "failed");
        this.failed = failed.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(failed));
    }

    /**
     * Returns the range.
     *
     * @return the range
     */
    @NonNull
    public ReportRange getRange() {
        return range;
    }

    /**
     * Returns the sales.
     *
     * @return the sales, or null when they could not be read
     */
    @Nullable
    public SalesReport getSales() {
        return sales;
    }

    /**
     * Returns the utang collected.
     *
     * @return the figures, or null when they could not be read
     */
    @Nullable
    public UtangCollected getUtang() {
        return utang;
    }

    /**
     * Returns the expenses.
     *
     * @return the summary, or null when it could not be read
     */
    @Nullable
    public ExpenseSummary getExpenses() {
        return expenses;
    }

    /**
     * Returns sales minus expenses.
     *
     * @return the result, or null when sales or expenses could not be read
     */
    @Nullable
    public NetResult getNet() {
        return net;
    }

    /**
     * Returns the completed and voided orders of the range, for the export.
     *
     * @return the orders
     */
    @NonNull
    public List<Order> getOrders() {
        return orders;
    }

    /**
     * Returns the sources that failed.
     *
     * @return the failed sources, empty when all loaded
     */
    @NonNull
    public Set<ReportSource> getFailed() {
        return failed;
    }

    /**
     * Tells whether a source loaded.
     *
     * @param source the source
     * @return true when it did not fail
     */
    public boolean isAvailable(@NonNull ReportSource source) {
        return !failed.contains(Objects.requireNonNull(source, "source"));
    }

    /**
     * Tells whether the export can be made: every source loaded.
     *
     * @return true when nothing failed
     */
    public boolean isExportable() {
        return failed.isEmpty();
    }

    /**
     * Tells whether nothing at all happened in the range.
     *
     * @return true when all sources loaded and hold no sales, voids, expenses or utang payments
     */
    public boolean isEmpty() {
        return failed.isEmpty() && sales.getOrderCount() == 0 && sales.getVoidedCount() == 0
                && expenses.getLines().isEmpty() && utang.getCount() == 0;
    }
}
