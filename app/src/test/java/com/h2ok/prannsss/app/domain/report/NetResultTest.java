package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.refill;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class NetResultTest {

    private static final ReportRange DEC_1 = ReportRange.day(LocalDate.of(2026, 12, 1));

    private static ExpenseSummary expenses(long amount) {
        Instant now = Instant.parse("2026-12-01T01:00:00Z");
        Expense e = new Expense.Builder().id("e1").date(LocalDate.of(2026, 12, 1)).category(ExpenseCategory.RENT)
                .amountCentavos(amount).createdAt(now).updatedAt(now).build();
        return ExpenseSummary.of(List.of(e), List.of(), DEC_1);
    }

    @Test
    public void netIsSalesMinusExpenses() {
        SalesReport sales = SalesReport.of(List.of(walkIn("w1", "2026-12-01T10:00", refill(4))), DEC_1);
        NetResult net = NetResult.of(sales, expenses(3_000L));
        assertEquals(10_000L, net.getSalesCentavos());
        assertEquals(3_000L, net.getExpensesCentavos());
        assertEquals(7_000L, net.getNetCentavos());
        assertFalse(net.isLoss());
    }

    @Test
    public void netCanBeNegative() {
        SalesReport sales = SalesReport.of(List.of(walkIn("w1", "2026-12-01T10:00", refill(1))), DEC_1);
        NetResult net = NetResult.of(sales, expenses(10_000L));
        assertEquals(-7_500L, net.getNetCentavos());
        assertTrue(net.isLoss());
    }

    @Test
    public void noSalesAndNoExpensesIsZero() {
        NetResult net = NetResult.of(SalesReport.of(List.of(), DEC_1), ExpenseSummary.of(List.of(), List.of(), DEC_1));
        assertEquals(0L, net.getNetCentavos());
        assertFalse(net.isLoss());
        assertEquals(net, NetResult.of(SalesReport.of(List.of(), DEC_1), ExpenseSummary.of(List.of(), List.of(), DEC_1)));
    }
}
