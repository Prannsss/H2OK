package com.h2ok.prannsss.app.ui.owner.reports;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * Words for a report period: {@code Tuesday, Dec 1}, {@code Nov 30 – Dec 6}, {@code December 2026} and
 * {@code Nov 1 – Nov 15, 2026}. A day or week outside the current year also shows its year. Utility
 * class.
 */
public final class ReportPeriodLabels {

    private static final String SEPARATOR = " – ";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_YEAR = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy",
            Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_YEAR = DateTimeFormatter.ofPattern("MMM d, yyyy",
            Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private ReportPeriodLabels() {
    }

    /**
     * Returns the label of a range.
     *
     * @param range the range, required
     * @param today today in Manila, required; decides whether the year is shown
     * @return the label
     */
    @NonNull
    public static String of(@NonNull ReportRange range, @NonNull LocalDate today) {
        Objects.requireNonNull(range, "range");
        Objects.requireNonNull(today, "today");
        LocalDate start = range.getStartDate();
        LocalDate end = range.getEndDate();
        boolean currentYear = start.getYear() == today.getYear() && end.getYear() == today.getYear();
        switch (range.getKind()) {
            case DAY:
                return (currentYear ? DAY : DAY_YEAR).format(start);
            case WEEK:
                if (currentYear) {
                    return SHORT.format(start) + SEPARATOR + SHORT.format(end);
                }
                return SHORT_YEAR.format(start) + SEPARATOR + SHORT_YEAR.format(end);
            case MONTH:
                return MONTH.format(start);
            default:
                if (start.getYear() == end.getYear()) {
                    return SHORT.format(start) + SEPARATOR + SHORT_YEAR.format(end);
                }
                return SHORT_YEAR.format(start) + SEPARATOR + SHORT_YEAR.format(end);
        }
    }
}
