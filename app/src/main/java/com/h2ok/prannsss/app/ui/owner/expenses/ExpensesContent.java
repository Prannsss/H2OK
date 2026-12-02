package com.h2ok.prannsss.app.ui.owner.expenses;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.report.ExpenseSummary;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** What the Expenses list shows for one month: the total and the lines grouped by date. Immutable. */
public final class ExpensesContent {

    private final YearMonth month;
    private final long totalCentavos;
    private final List<ExpenseListItem> items;

    private ExpensesContent(YearMonth month, long totalCentavos, List<ExpenseListItem> items) {
        this.month = month;
        this.totalCentavos = totalCentavos;
        this.items = List.copyOf(items);
    }

    /**
     * Groups the lines of a summary by date, newest day first.
     *
     * @param month the month shown, required
     * @param summary the month's expenses and automatic stock purchases, required
     * @return the content
     */
    @NonNull
    public static ExpensesContent of(@NonNull YearMonth month, @NonNull ExpenseSummary summary) {
        Objects.requireNonNull(month, "month");
        Objects.requireNonNull(summary, "summary");
        List<ExpenseListItem> items = new ArrayList<>();
        LocalDate day = null;
        int headerAt = -1;
        long dayTotal = 0L;
        for (ExpenseSummary.Line line : summary.getLines()) {
            if (!line.getDate().equals(day)) {
                closeDay(items, headerAt, day, dayTotal);
                day = line.getDate();
                headerAt = items.size();
                items.add(ExpenseListItem.header(day, 0L));
                dayTotal = 0L;
            }
            dayTotal += line.getAmountCentavos();
            items.add(ExpenseListItem.line(line));
        }
        closeDay(items, headerAt, day, dayTotal);
        return new ExpensesContent(month, summary.getTotalCentavos(), items);
    }

    private static void closeDay(List<ExpenseListItem> items, int headerAt, LocalDate day, long dayTotal) {
        if (day != null) {
            items.set(headerAt, ExpenseListItem.header(day, dayTotal));
        }
    }

    /**
     * Returns the month shown.
     *
     * @return the month
     */
    @NonNull
    public YearMonth getMonth() {
        return month;
    }

    /**
     * Returns the month total, stock purchases included.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns the rows: a heading for each date followed by its lines.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<ExpenseListItem> getItems() {
        return items;
    }

    /**
     * Tells whether the month has no expense at all.
     *
     * @return true when empty
     */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExpensesContent)) {
            return false;
        }
        ExpensesContent other = (ExpensesContent) o;
        return totalCentavos == other.totalCentavos && month.equals(other.month) && items.equals(other.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(month, totalCentavos, items);
    }

    @NonNull
    @Override
    public String toString() {
        return "ExpensesContent{" + month + " total=" + totalCentavos + " rows=" + items.size() + '}';
    }
}
