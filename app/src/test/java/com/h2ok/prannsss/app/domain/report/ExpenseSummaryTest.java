package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.manila;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.StockMovement;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class ExpenseSummaryTest {

    private static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");
    private static final ReportRange DECEMBER = ReportRange.month(java.time.YearMonth.of(2026, 12));

    private static Expense expense(String id, String date, ExpenseCategory category, long amount) {
        return new Expense.Builder().id(id).date(LocalDate.parse(date)).category(category).amountCentavos(amount)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    private static StockMovement stockIn(String id, String itemId, Long cost, String at) {
        return StockMovement.stockIn(itemId, Quantity.ofUnits(10), cost, manila(at), "Supplier").withId(id);
    }

    @Test
    public void addsExpensesInTheRangeAndGroupsByCategoryLargestFirst() {
        List<Expense> expenses = List.of(
                expense("e1", "2026-12-03", ExpenseCategory.ELECTRICITY, 250_000L),
                expense("e2", "2026-12-10", ExpenseCategory.RENT, 800_000L),
                expense("e3", "2026-12-20", ExpenseCategory.ELECTRICITY, 100_000L),
                expense("old", "2026-11-30", ExpenseCategory.RENT, 999_999L),
                expense("later", "2027-01-01", ExpenseCategory.RENT, 999_999L));
        ExpenseSummary summary = ExpenseSummary.of(expenses, List.of(), DECEMBER);
        assertEquals(1_150_000L, summary.getTotalCentavos());
        assertEquals(3, summary.getLines().size());
        assertEquals(2, summary.getCategories().size());
        assertEquals(ExpenseCategory.RENT, summary.getCategories().get(0).getCategory());
        assertEquals(800_000L, summary.getCategories().get(0).getTotalCentavos());
        assertEquals(ExpenseCategory.ELECTRICITY, summary.getCategories().get(1).getCategory());
        assertEquals(350_000L, summary.getCategories().get(1).getTotalCentavos());
        assertEquals(2, summary.getCategories().get(1).getCount());
    }

    @Test
    public void linesAreNewestDateFirst() {
        List<Expense> expenses = List.of(
                expense("e1", "2026-12-03", ExpenseCategory.RENT, 1L),
                expense("e2", "2026-12-20", ExpenseCategory.RENT, 1L),
                expense("e3", "2026-12-10", ExpenseCategory.RENT, 1L));
        List<ExpenseSummary.Line> lines = ExpenseSummary.of(expenses, List.of(), DECEMBER).getLines();
        assertEquals("e2", lines.get(0).getSourceId());
        assertEquals("e3", lines.get(1).getSourceId());
        assertEquals("e1", lines.get(2).getSourceId());
        assertFalse(lines.get(0).isAutomatic());
        assertNull(lines.get(0).getItemId());
    }

    @Test
    public void stockInsWithACostBecomeAutomaticStockPurchases() {
        List<StockMovement> stockIns = List.of(
                stockIn("m1", "filters", 150_000L, "2026-12-05T10:00"),
                stockIn("m2", "caps", 20_000L, "2026-12-06T10:00"));
        ExpenseSummary summary = ExpenseSummary.of(List.of(), stockIns, DECEMBER);
        assertEquals(170_000L, summary.getTotalCentavos());
        assertEquals(1, summary.getCategories().size());
        assertEquals(ExpenseCategory.STOCK_PURCHASES, summary.getCategories().get(0).getCategory());
        ExpenseSummary.Line line = summary.getLines().get(1);
        assertTrue(line.isAutomatic());
        assertEquals("filters", line.getItemId());
        assertEquals("m1", line.getSourceId());
        assertEquals(LocalDate.of(2026, 12, 5), line.getDate());
        assertEquals(150_000L, line.getAmountCentavos());
        assertEquals("Supplier", line.getNote());
    }

    @Test
    public void stockInsWithoutACostOrWithZeroCostAreIgnored() {
        List<StockMovement> stockIns = List.of(
                stockIn("m1", "filters", null, "2026-12-05T10:00"),
                stockIn("m2", "caps", 0L, "2026-12-05T11:00"));
        ExpenseSummary summary = ExpenseSummary.of(List.of(), stockIns, DECEMBER);
        assertEquals(0L, summary.getTotalCentavos());
        assertTrue(summary.getLines().isEmpty());
        assertTrue(summary.getCategories().isEmpty());
    }

    @Test
    public void stockInsOutsideTheRangeAreIgnoredAndTheEdgesFollowManilaMidnight() {
        List<StockMovement> stockIns = List.of(
                stockIn("in1", "a", 100L, "2026-12-01T00:00"),
                stockIn("in2", "a", 100L, "2026-12-31T23:59"),
                stockIn("out1", "a", 100L, "2026-11-30T23:59"),
                stockIn("out2", "a", 100L, "2027-01-01T00:00"));
        ExpenseSummary summary = ExpenseSummary.of(List.of(), stockIns, DECEMBER);
        assertEquals(200L, summary.getTotalCentavos());
        assertEquals(2, summary.getLines().size());
    }

    @Test
    public void onlyStockInMovementsCount() {
        StockMovement adjust = StockMovement.adjust("a", Quantity.ofUnits(1), AdjustReason.COUNT_CORRECTION, "x",
                manila("2026-12-05T10:00")).withId("adj");
        assertEquals(0L, ExpenseSummary.of(List.of(), List.of(adjust), DECEMBER).getTotalCentavos());
    }

    @Test
    public void manualExpensesAndStockPurchasesAreAddedTogether() {
        ExpenseSummary summary = ExpenseSummary.of(
                List.of(expense("e1", "2026-12-03", ExpenseCategory.SALARIES, 1_000_000L)),
                List.of(stockIn("m1", "filters", 150_000L, "2026-12-05T10:00")), DECEMBER);
        assertEquals(1_150_000L, summary.getTotalCentavos());
        assertEquals(ExpenseCategory.SALARIES, summary.getCategories().get(0).getCategory());
        assertEquals(ExpenseCategory.STOCK_PURCHASES, summary.getCategories().get(1).getCategory());
    }

    @Test
    public void emptyGivesZero() {
        ExpenseSummary summary = ExpenseSummary.of(List.of(), List.of(), DECEMBER);
        assertEquals(0L, summary.getTotalCentavos());
        assertEquals(DECEMBER, summary.getRange());
    }
}
