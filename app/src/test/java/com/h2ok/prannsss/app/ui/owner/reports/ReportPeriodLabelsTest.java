package com.h2ok.prannsss.app.ui.owner.reports;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.report.ReportRange;

import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;

public class ReportPeriodLabelsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Test
    public void aDayShowsTheWeekdayAndDate() {
        assertEquals("Tuesday, Dec 1", ReportPeriodLabels.of(ReportRange.day(LocalDate.of(2026, 12, 1)), TODAY));
    }

    @Test
    public void aWeekShowsItsFirstAndLastDay() {
        assertEquals("Nov 30 – Dec 6", ReportPeriodLabels.of(ReportRange.week(LocalDate.of(2026, 12, 2)), TODAY));
    }

    @Test
    public void aMonthShowsMonthAndYear() {
        assertEquals("December 2026", ReportPeriodLabels.of(ReportRange.month(YearMonth.of(2026, 12)), TODAY));
    }

    @Test
    public void aCustomRangeShowsTheYearAtTheEnd() {
        assertEquals("Nov 1 – Nov 15, 2026", ReportPeriodLabels.of(
                ReportRange.custom(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15)), TODAY));
        assertEquals("Dec 20, 2025 – Jan 5, 2026", ReportPeriodLabels.of(
                ReportRange.custom(LocalDate.of(2025, 12, 20), LocalDate.of(2026, 1, 5)), TODAY));
    }

    @Test
    public void aDayOrWeekOfAnotherYearShowsTheYear() {
        assertEquals("Monday, Dec 1, 2025", ReportPeriodLabels.of(ReportRange.day(LocalDate.of(2025, 12, 1)), TODAY));
        assertEquals("Dec 29, 2025 – Jan 4, 2026",
                ReportPeriodLabels.of(ReportRange.week(LocalDate.of(2026, 1, 1)), TODAY));
    }
}
