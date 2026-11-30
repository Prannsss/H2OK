package com.h2ok.prannsss.app.domain;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.owner.sales.SalesFixtures;

import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class DaySalesSummaryTest {

    private static final Instant AT = SalesFixtures.SALE_TIME;
    private static final long SALE = 6_500L;

    @Test
    public void emptyDayIsZero() {
        DaySalesSummary summary = DaySalesSummary.of(List.of());

        assertEquals(0L, summary.getTotalCentavos());
        assertEquals(0, summary.getCount());
        for (PaymentMethod method : PaymentMethod.values()) {
            assertEquals(0L, summary.getTotalCentavos(method));
            assertEquals(0, summary.getCount(method));
        }
    }

    @Test
    public void addsUpSalesAndSplitsThemByMethod() {
        List<Order> orders = List.of(
                SalesFixtures.cashSale("a", 1, AT),
                SalesFixtures.cashSale("b", 2, AT),
                SalesFixtures.gcashSale("c", 3, AT),
                SalesFixtures.mayaSale("d", 4, AT),
                SalesFixtures.utangSale("e", 5, AT, "cust1", "Aling Nena"));

        DaySalesSummary summary = DaySalesSummary.of(orders);

        assertEquals(5 * SALE, summary.getTotalCentavos());
        assertEquals(5, summary.getCount());
        assertEquals(2 * SALE, summary.getTotalCentavos(PaymentMethod.CASH));
        assertEquals(2, summary.getCount(PaymentMethod.CASH));
        assertEquals(SALE, summary.getTotalCentavos(PaymentMethod.GCASH));
        assertEquals(SALE, summary.getTotalCentavos(PaymentMethod.MAYA));
        assertEquals(SALE, summary.getTotalCentavos(PaymentMethod.UTANG));
    }

    @Test
    public void voidedSalesAreLeftOutOfEveryTotal() {
        Order voidedCash = SalesFixtures.voided(SalesFixtures.cashSale("b", 2, AT),
                VoidReason.WRONG_AMOUNT, null);
        List<Order> orders = List.of(SalesFixtures.cashSale("a", 1, AT), voidedCash,
                SalesFixtures.gcashSale("c", 3, AT));

        DaySalesSummary summary = DaySalesSummary.of(orders);

        assertEquals(2 * SALE, summary.getTotalCentavos());
        assertEquals(2, summary.getCount());
        assertEquals(SALE, summary.getTotalCentavos(PaymentMethod.CASH));
        assertEquals(1, summary.getCount(PaymentMethod.CASH));
    }

    @Test
    public void pendingNumbersStillCount() {
        DaySalesSummary summary = DaySalesSummary.of(List.of(SalesFixtures.pendingSale("p", AT)));

        assertEquals(SALE, summary.getTotalCentavos());
        assertEquals(1, summary.getCount());
    }
}
