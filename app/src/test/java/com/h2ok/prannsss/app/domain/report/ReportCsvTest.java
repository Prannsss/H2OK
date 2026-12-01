package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.refill;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public class ReportCsvTest {

    private static final ReportLabels LABELS = new PlainReportLabels();
    private static final ReportRange DEC_1 = ReportRange.day(LocalDate.of(2026, 12, 1));
    private static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");

    private static String build(ReportRange range, List<Order> orders, List<Expense> expenses,
            List<com.h2ok.prannsss.app.domain.model.CreditEntry> credit) {
        SalesReport sales = SalesReport.of(orders, range);
        ExpenseSummary summary = ExpenseSummary.of(expenses, List.of(), range);
        return ReportCsv.build(range, sales, UtangCollected.of(credit, range), summary,
                NetResult.of(sales, summary), orders, LABELS);
    }

    private static Expense expense(String id, ExpenseCategory category, long amount, String note) {
        return new Expense.Builder().id(id).date(LocalDate.of(2026, 12, 1)).category(category)
                .amountCentavos(amount).note(note).createdAt(NOW).updatedAt(NOW).build();
    }

    @Test
    public void wholeFileHasTheSectionsInOrderWithExactCells() {
        Order sale = walkIn("w1", "2026-12-01T09:15", refill(2));
        String csv = build(DEC_1, List.of(sale),
                List.of(expense("e1", ExpenseCategory.RENT, 100_000L, "Dec, \"main\" site")),
                List.of());
        String number = sale.getNumber().getValue();
        String expected = "\uFEFF"
                + "Summary\r\n"
                + "Item,Value\r\n"
                + "Period,2026-12-01\r\n"
                + "Sales,50.00\r\n"
                + "Orders,1\r\n"
                + "Utang collected,0.00\r\n"
                + "Expenses,1000.00\r\n"
                + "Net,-950.00\r\n"
                + "\r\n"
                + "Sales by product\r\n"
                + "Product,Quantity,Total\r\n"
                + "Round 5 gal Purified,2,50.00\r\n"
                + "\r\n"
                + "Sales by payment method\r\n"
                + "Payment method,Demo,Orders,Total\r\n"
                + "Cash,No,1,50.00\r\n"
                + "GCash,Yes,0,0.00\r\n"
                + "Maya,Yes,0,0.00\r\n"
                + "Utang,No,0,0.00\r\n"
                + "\r\n"
                + "Expenses\r\n"
                + "Date,Category,Amount,Note\r\n"
                + "2026-12-01,Rent,1000.00,\"Dec, \"\"main\"\" site\"\r\n"
                + "\r\n"
                + "Orders\r\n"
                + "Order number,Date and time,Channel,Fulfilment,Payment method,Status,Total\r\n"
                + number + ",2026-12-01 09:15,Walk-in,Pickup,Cash,Completed,50.00\r\n";
        assertEquals(expected, csv);
    }

    @Test
    public void utangCollectedAndDemoMethodsAppearInTheirCells() {
        List<Order> orders = List.of(walkIn("w1", "2026-12-01T09:15", PaymentMethod.GCASH, refill(1)));
        String csv = build(DEC_1, orders, List.of(), List.of(ReportFixtures.payment("p1", 120, PaymentMethod.CASH,
                "2026-12-01T10:00")));
        assertTrue(csv.contains("Utang collected,120.00\r\n"));
        assertTrue(csv.contains("GCash,Yes,1,25.00\r\n"));
        assertTrue(csv.contains("Maya,Yes,0,0.00\r\n"));
    }

    @Test
    public void multiDayRangesShowTheStartAndEndDate() {
        String csv = build(ReportRange.month(YearMonth.of(2026, 12)), List.of(), List.of(), List.of());
        assertTrue(csv.contains("Period,2026-12-01 to 2026-12-31\r\n"));
    }

    @Test
    public void everyLineEndsWithCrLfAndThereIsNoBareLineFeed() {
        String csv = build(DEC_1, List.of(walkIn("w1", "2026-12-01T09:15", refill(1))), List.of(), List.of());
        assertTrue(csv.endsWith("\r\n"));
        assertEquals(-1, csv.replace("\r\n", "").indexOf('\n'));
    }

    @Test
    public void noMoneyCellHasAPesoSignOrAThousandsSeparator() {
        List<Order> orders = List.of(walkIn("w1", "2026-12-01T09:15", refill(100)));
        String csv = build(DEC_1, orders, List.of(), List.of());
        assertTrue(csv.contains("Sales,2500.00\r\n"));
        assertTrue(!csv.contains("₱"));
        assertTrue(!csv.contains("2,500"));
    }

    @Test
    public void ordersAreListedByTimeAndIncludeVoidedOnes() {
        Order early = walkIn("w1", "2026-12-01T08:00", refill(1));
        Order late = walkIn("w2", "2026-12-01T18:00", refill(1));
        Order voided = ReportFixtures.voided(walkIn("w3", "2026-12-01T12:00", refill(1)), "2026-12-01T13:00");
        List<Order> all = new ArrayList<>(List.of(late, voided, early));
        String csv = build(DEC_1, all, List.of(), List.of());
        int e = csv.indexOf("2026-12-01 08:00");
        int v = csv.indexOf("2026-12-01 12:00");
        int l = csv.indexOf("2026-12-01 18:00");
        assertTrue(e > 0 && e < v && v < l);
        assertTrue(csv.contains("2026-12-01 12:00,Walk-in,Pickup,Cash,Voided,25.00\r\n"));
    }

    @Test
    public void orderTimesAreManilaTimeNotUtc() {
        String csv = build(DEC_1, List.of(walkIn("w1", "2026-12-01T23:30", refill(1))), List.of(), List.of());
        assertTrue(csv.contains("2026-12-01 23:30,Walk-in"));
    }

    @Test
    public void fileNamesFollowTheRange() {
        assertEquals("H2OK-report-2026-12.csv", ReportCsv.fileName(ReportRange.month(YearMonth.of(2026, 12))));
        assertEquals("H2OK-report-2027-02.csv", ReportCsv.fileName(ReportRange.month(YearMonth.of(2027, 2))));
        assertEquals("H2OK-report-2026-12-01.csv", ReportCsv.fileName(DEC_1));
        assertEquals("H2OK-report-2026-11-24_2026-11-30.csv",
                ReportCsv.fileName(ReportRange.custom(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 30))));
        assertEquals("H2OK-report-2026-11-30_2026-12-06.csv",
                ReportCsv.fileName(ReportRange.week(LocalDate.of(2026, 12, 2))));
    }
}
