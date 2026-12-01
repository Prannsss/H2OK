package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Everything spent in a {@link ReportRange} (plan decision D2): the expenses the owner entered
 * whose date is in the range, plus an automatic "Stock purchases" line for each stock-in movement
 * that has a cost (a stock-in with no cost, or a cost of zero, adds nothing) and happened in the range.
 * Immutable.
 */
public final class ExpenseSummary {

    /** One line of the summary: a manual expense or an automatic stock purchase. */
    public static final class Line {

        private final String sourceId;
        private final LocalDate date;
        private final ExpenseCategory category;
        private final long amountCentavos;
        private final String note;
        private final String itemId;

        Line(String sourceId, LocalDate date, ExpenseCategory category, long amountCentavos, String note,
                String itemId) {
            this.sourceId = sourceId;
            this.date = date;
            this.category = category;
            this.amountCentavos = amountCentavos;
            this.note = note;
            this.itemId = itemId;
        }

        /**
         * Returns the id of the expense, or of the stock movement for an automatic line.
         *
         * @return the id
         */
        @NonNull
        public String getSourceId() {
            return sourceId;
        }

        /**
         * Returns the day, in Manila.
         *
         * @return the date
         */
        @NonNull
        public LocalDate getDate() {
            return date;
        }

        /**
         * Returns the category ({@code STOCK_PURCHASES} for an automatic line).
         *
         * @return the category
         */
        @NonNull
        public ExpenseCategory getCategory() {
            return category;
        }

        /**
         * Returns the amount.
         *
         * @return centavos
         */
        public long getAmountCentavos() {
            return amountCentavos;
        }

        /**
         * Returns the note.
         *
         * @return the note, or null (for an automatic line, the stock-in note when it has one)
         */
        @Nullable
        public String getNote() {
            return note;
        }

        /**
         * Returns the inventory item of an automatic stock purchase.
         *
         * @return the item id, or null for an expense the owner entered
         */
        @Nullable
        public String getItemId() {
            return itemId;
        }

        /**
         * Tells whether the line was added automatically from a stock-in.
         *
         * @return true for a stock purchase
         */
        public boolean isAutomatic() {
            return itemId != null;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Line)) {
                return false;
            }
            Line other = (Line) o;
            return sourceId.equals(other.sourceId) && date.equals(other.date) && category == other.category
                    && amountCentavos == other.amountCentavos && Objects.equals(note, other.note)
                    && Objects.equals(itemId, other.itemId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(sourceId, date, category, amountCentavos, note, itemId);
        }

        @NonNull
        @Override
        public String toString() {
            return "Line{" + sourceId + " " + date + " " + category + " " + amountCentavos + '}';
        }
    }

    /** The total of one category. */
    public static final class CategoryTotal {

        private final ExpenseCategory category;
        private final long totalCentavos;
        private final int count;

        CategoryTotal(ExpenseCategory category, long totalCentavos, int count) {
            this.category = category;
            this.totalCentavos = totalCentavos;
            this.count = count;
        }

        /**
         * Returns the category.
         *
         * @return the category
         */
        @NonNull
        public ExpenseCategory getCategory() {
            return category;
        }

        /**
         * Returns what was spent in the category.
         *
         * @return centavos
         */
        public long getTotalCentavos() {
            return totalCentavos;
        }

        /**
         * Returns how many lines the total adds up.
         *
         * @return the count
         */
        public int getCount() {
            return count;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof CategoryTotal)) {
                return false;
            }
            CategoryTotal other = (CategoryTotal) o;
            return category == other.category && totalCentavos == other.totalCentavos && count == other.count;
        }

        @Override
        public int hashCode() {
            return Objects.hash(category, totalCentavos, count);
        }

        @NonNull
        @Override
        public String toString() {
            return "CategoryTotal{" + category + " " + totalCentavos + " x" + count + '}';
        }
    }

    private final ReportRange range;
    private final List<Line> lines;
    private final List<CategoryTotal> categories;
    private final long totalCentavos;

    private ExpenseSummary(ReportRange range, List<Line> lines, List<CategoryTotal> categories, long total) {
        this.range = range;
        this.lines = List.copyOf(lines);
        this.categories = List.copyOf(categories);
        this.totalCentavos = total;
    }

    /**
     * Adds up what was spent in a range.
     *
     * @param expenses the owner's expenses (any dates), required
     * @param stockIns stock movements; only type IN with a positive cost inside the range count,
     *        required
     * @param range the period, required
     * @return the summary
     */
    @NonNull
    public static ExpenseSummary of(@NonNull List<Expense> expenses, @NonNull List<StockMovement> stockIns,
            @NonNull ReportRange range) {
        Objects.requireNonNull(expenses, "expenses");
        Objects.requireNonNull(stockIns, "stockIns");
        Objects.requireNonNull(range, "range");
        List<Line> lines = new ArrayList<>();
        for (Expense e : expenses) {
            if (range.containsDate(e.getDate())) {
                lines.add(new Line(e.getId(), e.getDate(), e.getCategory(), e.getAmountCentavos(), e.getNote(),
                        null));
            }
        }
        for (StockMovement m : stockIns) {
            Long cost = m.getCostCentavos();
            if (m.getType() == StockMovementType.IN && cost != null && cost > 0 && range.contains(m.getAt())) {
                String note = m.getNote() == null || m.getNote().isEmpty() ? null : m.getNote();
                lines.add(new Line(m.getId(), m.getAt().atZone(ReportRange.ZONE).toLocalDate(),
                        ExpenseCategory.STOCK_PURCHASES, cost, note, m.getItemId()));
            }
        }
        lines.sort(Comparator.comparing(Line::getDate).reversed().thenComparing(Line::getCategory)
                .thenComparing(Line::getSourceId));
        long total = 0L;
        Map<ExpenseCategory, long[]> byCategory = new EnumMap<>(ExpenseCategory.class);
        for (Line line : lines) {
            total = Math.addExact(total, line.getAmountCentavos());
            long[] sum = byCategory.computeIfAbsent(line.getCategory(), k -> new long[2]);
            sum[0] = Math.addExact(sum[0], line.getAmountCentavos());
            sum[1]++;
        }
        List<CategoryTotal> totals = new ArrayList<>();
        for (Map.Entry<ExpenseCategory, long[]> e : byCategory.entrySet()) {
            totals.add(new CategoryTotal(e.getKey(), e.getValue()[0], (int) e.getValue()[1]));
        }
        totals.sort(Comparator.comparingLong(CategoryTotal::getTotalCentavos).reversed()
                .thenComparing(CategoryTotal::getCategory));
        return new ExpenseSummary(range, lines, totals, total);
    }

    /**
     * Returns the period.
     *
     * @return the range
     */
    @NonNull
    public ReportRange getRange() {
        return range;
    }

    /**
     * Returns every line, newest date first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Line> getLines() {
        return lines;
    }

    /**
     * Returns the totals by category, largest first; categories with nothing spent are left out.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<CategoryTotal> getCategories() {
        return categories;
    }

    /**
     * Returns everything spent.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExpenseSummary)) {
            return false;
        }
        ExpenseSummary other = (ExpenseSummary) o;
        return range.equals(other.range) && lines.equals(other.lines) && categories.equals(other.categories)
                && totalCentavos == other.totalCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(range, lines, categories, totalCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "ExpenseSummary{" + range + " total=" + totalCentavos + " lines=" + lines.size() + '}';
    }
}
