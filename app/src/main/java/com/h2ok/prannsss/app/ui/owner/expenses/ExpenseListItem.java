package com.h2ok.prannsss.app.ui.owner.expenses;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.report.ExpenseSummary;

import java.time.LocalDate;
import java.util.Objects;

/** One row of the expense list: a date heading with that day's total, or one expense line. Immutable. */
public final class ExpenseListItem {

    private final LocalDate date;
    private final long dayTotalCentavos;
    private final ExpenseSummary.Line line;

    private ExpenseListItem(LocalDate date, long dayTotalCentavos, @Nullable ExpenseSummary.Line line) {
        this.date = Objects.requireNonNull(date, "date");
        this.dayTotalCentavos = dayTotalCentavos;
        this.line = line;
    }

    /**
     * Creates a date heading.
     *
     * @param date the day, required
     * @param dayTotalCentavos what was spent that day
     * @return the heading row
     */
    @NonNull
    public static ExpenseListItem header(@NonNull LocalDate date, long dayTotalCentavos) {
        return new ExpenseListItem(date, dayTotalCentavos, null);
    }

    /**
     * Creates an expense line row.
     *
     * @param line the line, required
     * @return the line row
     */
    @NonNull
    public static ExpenseListItem line(@NonNull ExpenseSummary.Line line) {
        Objects.requireNonNull(line, "line");
        return new ExpenseListItem(line.getDate(), 0L, line);
    }

    /**
     * Tells whether this is a date heading.
     *
     * @return true for a heading
     */
    public boolean isHeader() {
        return line == null;
    }

    /**
     * Returns the day of the heading or line.
     *
     * @return the date
     */
    @NonNull
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns the day total of a heading.
     *
     * @return centavos; zero for a line
     */
    public long getDayTotalCentavos() {
        return dayTotalCentavos;
    }

    /**
     * Returns the line.
     *
     * @return the line, or null for a heading
     */
    @Nullable
    public ExpenseSummary.Line getLine() {
        return line;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExpenseListItem)) {
            return false;
        }
        ExpenseListItem other = (ExpenseListItem) o;
        return dayTotalCentavos == other.dayTotalCentavos && date.equals(other.date)
                && Objects.equals(line, other.line);
    }

    @Override
    public int hashCode() {
        return Objects.hash(date, dayTotalCentavos, line);
    }

    @NonNull
    @Override
    public String toString() {
        return "ExpenseListItem{" + date + (line == null ? " header " + dayTotalCentavos : " " + line) + '}';
    }
}
