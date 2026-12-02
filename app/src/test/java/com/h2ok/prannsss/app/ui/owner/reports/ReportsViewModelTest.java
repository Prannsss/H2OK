package com.h2ok.prannsss.app.ui.owner.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.report.PlainReportLabels;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public class ReportsViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private MutableClock clock;
    private ReportsFixtures.Sources sources;
    private RecordingExporter exporter;
    private UiState<ReportContent> latest;
    private ConsumableEvent<Result<File>> lastExport;

    /** Keeps what was exported instead of writing a file. */
    private static final class RecordingExporter implements CsvExporter {
        private final List<String> names = new ArrayList<>();
        private final List<String> texts = new ArrayList<>();
        private boolean fail;

        @NonNull
        @Override
        public File export(@NonNull String fileName, @NonNull String text) throws IOException {
            if (fail) {
                throw new IOException("disk full");
            }
            names.add(fileName);
            texts.add(text);
            return new File(fileName);
        }
    }

    @Before
    public void setUp() {
        clock = ReportsFixtures.clock();
        sources = new ReportsFixtures.Sources(clock);
        exporter = new RecordingExporter();
    }

    private ReportsViewModel open() {
        return open(new SavedStateHandle());
    }

    private ReportsViewModel open(SavedStateHandle saved) {
        ReportsViewModel viewModel = new ReportsViewModel(saved, sources.orders, sources.expenses,
                sources.inventory, sources.customers, new PlainReportLabels(), exporter, clock);
        viewModel.getState().observeForever(state -> latest = state);
        viewModel.getExported().observeForever(event -> lastExport = event);
        return viewModel;
    }

    private ReportContent data() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    private void smallMonth() {
        sources.orders.putOrder(ReportsFixtures.walkIn("a1", "2026-12-02T09:00", 2));
        sources.orders.putOrder(ReportsFixtures.walkIn("a2", "2026-12-03T10:00", 4));
        sources.expenses.putExpense(ReportsFixtures.expense("e1", "2026-12-05", ExpenseCategory.ELECTRICITY, 3_000L,
                null));
        sources.inventory.stockIns.add(ReportsFixtures.stockIn("s1", "2026-12-04T09:00", 2_000L));
        sources.customers.payments.add(ReportsFixtures.payment("p1", 10, PaymentMethod.CASH, "2026-12-06T10:00"));
    }

    // ---- Range ----

    @Test
    public void startsOnThisMonth() {
        ReportsViewModel viewModel = open();

        assertEquals(ReportRange.month(YearMonth.of(2026, 12)), viewModel.getRange().getValue());
        assertEquals(ReportRange.Kind.MONTH, data().getRange().getKind());
    }

    @Test
    public void previousAndNextStepThroughMonths() {
        smallMonth();
        ReportsViewModel viewModel = open();
        assertFalse("next month starts after today", viewModel.canGoNext());

        viewModel.previous();

        assertEquals(ReportRange.month(YearMonth.of(2026, 11)), viewModel.getRange().getValue());
        assertEquals(0, data().getSales().getOrderCount());
        assertTrue(viewModel.canGoNext());

        viewModel.next();

        assertEquals(ReportRange.month(YearMonth.of(2026, 12)), viewModel.getRange().getValue());
        assertEquals(2, data().getSales().getOrderCount());
    }

    @Test
    public void nextDoesNothingWhenTheNextPeriodStartsAfterToday() {
        ReportsViewModel viewModel = open();

        viewModel.next();

        assertEquals(ReportRange.month(YearMonth.of(2026, 12)), viewModel.getRange().getValue());
    }

    @Test
    public void dayAndWeekStepsStopAtToday() {
        ReportsViewModel viewModel = open();
        viewModel.selectKind(ReportRange.Kind.DAY);
        assertEquals(ReportRange.day(LocalDate.of(2026, 12, 28)), viewModel.getRange().getValue());
        assertFalse(viewModel.canGoNext());

        viewModel.previous();
        assertTrue(viewModel.canGoNext());
        viewModel.next();
        assertFalse(viewModel.canGoNext());

        viewModel.selectKind(ReportRange.Kind.WEEK);
        assertEquals(ReportRange.week(LocalDate.of(2026, 12, 28)), viewModel.getRange().getValue());
        assertFalse(viewModel.canGoNext());
    }

    @Test
    public void switchingKindKeepsAPastPeriod() {
        ReportsViewModel viewModel = open();
        viewModel.previous();

        viewModel.selectKind(ReportRange.Kind.DAY);

        assertEquals(ReportRange.day(LocalDate.of(2026, 11, 1)), viewModel.getRange().getValue());
    }

    @Test
    public void aCustomRangeIsAppliedAndHasNoArrows() {
        ReportsViewModel viewModel = open();

        assertNull(viewModel.setCustomRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15)));

        assertEquals(ReportRange.custom(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15)),
                viewModel.getRange().getValue());
        assertFalse(viewModel.canStep());
        assertFalse(viewModel.canGoNext());
        viewModel.previous();
        assertEquals(ReportRange.Kind.CUSTOM, viewModel.getRange().getValue().getKind());
    }

    @Test
    public void aCustomRangeIsValidated() {
        ReportsViewModel viewModel = open();
        ReportRange before = viewModel.getRange().getValue();

        assertEquals(ReportsViewModel.RangeProblem.FROM_AFTER_TO,
                viewModel.setCustomRange(LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 1)));
        assertEquals(ReportsViewModel.RangeProblem.TOO_LONG,
                viewModel.setCustomRange(LocalDate.of(2025, 11, 1), LocalDate.of(2026, 11, 30)));
        assertEquals(ReportsViewModel.RangeProblem.IN_FUTURE,
                viewModel.setCustomRange(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 29)));

        assertEquals(before, viewModel.getRange().getValue());
        assertNull(viewModel.setCustomRange(LocalDate.of(2025, 12, 28), LocalDate.of(2026, 12, 28)));
    }

    @Test
    public void theRangeSurvivesARecreatedViewModel() {
        SavedStateHandle saved = new SavedStateHandle();
        ReportsViewModel first = open(saved);
        first.setCustomRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));

        ReportsViewModel second = open(saved);

        assertEquals(ReportRange.custom(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15)),
                second.getRange().getValue());
    }

    @Test
    public void aSavedWeekIsRestoredAsAWeek() {
        SavedStateHandle saved = new SavedStateHandle();
        ReportsViewModel first = open(saved);
        first.selectKind(ReportRange.Kind.WEEK);

        ReportsViewModel second = open(saved);

        assertEquals(ReportRange.week(LocalDate.of(2026, 12, 28)), second.getRange().getValue());
    }

    // ---- Data ----

    @Test
    public void allSourcesAreCombinedIntoTheTotals() {
        smallMonth();
        open();

        ReportContent content = data();

        assertTrue(content.getFailed().isEmpty());
        assertEquals(15_000L, content.getSales().getTotalCentavos());
        assertEquals(2, content.getSales().getOrderCount());
        assertEquals(6L, content.getSales().getRefillCount());
        assertEquals(5_000L, content.getExpenses().getTotalCentavos());
        assertEquals(2_000L, content.getExpenses().getCategories().stream()
                .filter(c -> c.getCategory() == ExpenseCategory.STOCK_PURCHASES).findFirst().orElseThrow()
                .getTotalCentavos());
        assertEquals(1_000L, content.getUtang().getTotalCentavos());
        assertEquals(1, content.getUtang().getCount());
        assertEquals(10_000L, content.getNet().getNetCentavos());
        assertFalse(content.getNet().isLoss());
        assertTrue(content.isExportable());
    }

    @Test
    public void voidedOrdersAreListedAndNotCounted() {
        smallMonth();
        sources.orders.putOrder(ReportsFixtures.voidedAt(
                ReportsFixtures.walkIn("v1", "2026-12-07T09:00", 1), "2026-12-07T09:10"));
        open();

        ReportContent content = data();

        assertEquals(2, content.getSales().getOrderCount());
        assertEquals(1, content.getSales().getVoidedCount());
        assertEquals(2_500L, content.getSales().getVoidedTotalCentavos());
        assertEquals(3, content.getOrders().size());
    }

    @Test
    public void expensesAboveSalesAreANetLoss() {
        sources.orders.putOrder(ReportsFixtures.walkIn("a1", "2026-12-02T09:00", 1));
        sources.expenses.putExpense(ReportsFixtures.expense("e1", "2026-12-05", ExpenseCategory.RENT, 10_000L, null));
        open();

        assertTrue(data().getNet().isLoss());
        assertEquals(-7_500L, data().getNet().getNetCentavos());
    }

    @Test
    public void changingTheRangeReadsTheDataOfTheNewRange() {
        smallMonth();
        sources.orders.putOrder(ReportsFixtures.walkIn("n1", "2026-11-10T09:00", 3));
        ReportsViewModel viewModel = open();
        assertEquals(15_000L, data().getSales().getTotalCentavos());

        viewModel.previous();

        assertEquals(7_500L, data().getSales().getTotalCentavos());
        assertEquals(0L, data().getExpenses().getTotalCentavos());
    }

    @Test
    public void aFailedSourceIsReportedWhileTheRestStays() {
        smallMonth();
        sources.inventory.fail = true;

        open();
        ReportContent content = data();

        assertTrue(content.getFailed().contains(ReportSource.EXPENSES));
        assertEquals(1, content.getFailed().size());
        assertNotNull(content.getSales());
        assertNotNull(content.getUtang());
        assertNull(content.getExpenses());
        assertNull(content.getNet());
        assertFalse(content.isExportable());
    }

    @Test
    public void aFailedSalesSourceHidesSalesAndNet() {
        smallMonth();
        sources.orders.failCompleted = true;

        open();
        ReportContent content = data();

        assertEquals(1, content.getFailed().size());
        assertTrue(content.getFailed().contains(ReportSource.SALES));
        assertNull(content.getSales());
        assertNull(content.getNet());
        assertNotNull(content.getExpenses());
    }

    @Test
    public void retryReadsAgainAfterAFailure() {
        smallMonth();
        sources.customers.fail = true;
        ReportsViewModel viewModel = open();
        assertTrue(data().getFailed().contains(ReportSource.UTANG));

        sources.customers.fail = false;
        viewModel.retry();

        assertTrue(data().getFailed().isEmpty());
        assertEquals(1_000L, data().getUtang().getTotalCentavos());
    }

    @Test
    public void staysLoadingUntilEverySourceAnswered() {
        sources.orders.hangCompleted = true;

        ReportsViewModel viewModel = open();

        assertTrue(latest.isLoading());
        assertNull(latest.getData());
        viewModel.export();
        assertTrue("nothing is exported while loading", exporter.names.isEmpty());
        assertNull(lastExport);
    }

    // ---- Export ----

    @Test
    public void exportWritesTheCsvOfTheShownRange() {
        smallMonth();
        ReportsViewModel viewModel = open();

        viewModel.export();

        assertEquals(List.of("H2OK-report-2026-12.csv"), exporter.names);
        String text = exporter.texts.get(0);
        assertTrue(text.startsWith("﻿"));
        assertTrue(text.contains("Net,100.00\r\n"));
        assertNotNull(lastExport);
        Result<File> result = lastExport.consume();
        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals("H2OK-report-2026-12.csv", result.getValue().getName());
        assertNull("an event is consumed once", lastExport.consume());
    }

    @Test
    public void exportNamesAFileAfterTheChosenRange() {
        ReportsViewModel viewModel = open();
        viewModel.setCustomRange(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 30));
        viewModel.export();
        viewModel.selectKind(ReportRange.Kind.DAY);
        viewModel.export();

        assertEquals(List.of("H2OK-report-2026-11-24_2026-11-30.csv", "H2OK-report-2026-11-24.csv"), exporter.names);
    }

    @Test
    public void exportDoesNothingWhileASourceIsFailed() {
        smallMonth();
        sources.inventory.fail = true;
        ReportsViewModel viewModel = open();

        viewModel.export();

        assertTrue(exporter.names.isEmpty());
        assertNull(lastExport);
    }

    @Test
    public void anExportThatCannotBeWrittenReportsAnError() {
        smallMonth();
        exporter.fail = true;
        ReportsViewModel viewModel = open();

        viewModel.export();

        Result<File> result = lastExport.consume();
        assertNotNull(result);
        assertFalse(result.isSuccess());
    }

    @Test
    public void theExportedTextHasTheFiveSectionsInOrderWithCrlfAndQuotedCommas() {
        sources.withBusyMonth();
        ReportsViewModel viewModel = open();

        viewModel.export();

        String text = exporter.texts.get(0);
        assertTrue("starts with the byte order mark", text.startsWith("﻿"));
        int summary = text.indexOf("Summary\r\n");
        int products = text.indexOf("\r\nSales by product\r\n");
        int methods = text.indexOf("\r\nSales by payment method\r\n");
        int expenses = text.indexOf("\r\nExpenses\r\n");
        int orders = text.indexOf("\r\nOrders\r\n");
        assertTrue(summary >= 0);
        assertTrue(summary < products && products < methods && methods < expenses && expenses < orders);
        assertFalse("every line ends with CRLF", text.replace("\r\n", "").contains("\n"));
        assertTrue("a product with a comma is quoted", text.contains("\"" + ReportsFixtures.COMMA_PRODUCT + "\","));
        assertTrue("demo payments are marked", text.contains("GCash,Yes,"));
        assertTrue(text.contains("Stock purchases"));
        assertTrue(text.contains(",Voided,"));
    }
}
