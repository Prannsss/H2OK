package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.appDelivery;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.cap;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.manila;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.refill;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.voided;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;

import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public class SalesReportTest {

    private static final ReportRange DEC_1 = ReportRange.day(LocalDate.of(2026, 12, 1));

    private static Order scheduledOnCredit(String at) {
        return ReportFixtures.order("sched_s1_20261201", Channel.SCHEDULE, Fulfilment.DELIVERY,
                OrderStatus.COMPLETED, PaymentStatus.ON_CREDIT, PaymentMethod.UTANG, manila(at).minusSeconds(10_800),
                manila(at), 2_000L, 0L, 0L, refill(1));
    }

    /** Four sales on 1 December plus noise outside the day and in other statuses. */
    private static List<Order> mixedDay() {
        List<Order> orders = new ArrayList<>();
        orders.add(walkIn("w1", "2026-12-01T09:15", refill(2)));
        orders.add(walkIn("w2", "2026-12-01T14:05", PaymentMethod.GCASH, refill(1), cap(1)));
        orders.add(appDelivery("a1", "2026-12-01T09:45", refill(3)));
        orders.add(scheduledOnCredit("2026-12-01T22:30"));
        orders.add(walkIn("before", "2026-11-30T23:59", refill(5)));
        orders.add(walkIn("after", "2026-12-02T00:00", refill(5)));
        orders.add(ReportFixtures.order("pending", Channel.APP, Fulfilment.PICKUP, OrderStatus.PENDING,
                PaymentStatus.UNPAID, PaymentMethod.CASH, manila("2026-12-01T08:00"), null, 0L, 0L, 0L, refill(9)));
        return orders;
    }

    @Test
    public void countsWalkInAppAndScheduledSalesCompletedInTheRange() {
        SalesReport report = SalesReport.of(mixedDay(), DEC_1);
        // 5000 + 3500 + (7500 + 2000) + (2500 + 2000)
        assertEquals(22_500L, report.getTotalCentavos());
        assertEquals(4, report.getOrderCount());
        assertEquals(4, report.getSales().size());
    }

    @Test
    public void refillCountIsRefillUnitsAndDeliveryCountIsNonPickupOrders() {
        SalesReport report = SalesReport.of(mixedDay(), DEC_1);
        assertEquals(7L, report.getRefillCount());
        assertEquals(2, report.getDeliveryCount());
    }

    @Test
    public void fetchOrdersCountAsDeliveriesAndTheirFeeIsReported() {
        Order fetch = ReportFixtures.order("f1", Channel.APP, Fulfilment.FETCH_REFILL, OrderStatus.COMPLETED,
                PaymentStatus.PAID, PaymentMethod.CASH, manila("2026-12-01T08:00"), manila("2026-12-01T11:00"),
                0L, 3_000L, 0L, refill(2));
        SalesReport report = SalesReport.of(List.of(fetch), DEC_1);
        assertEquals(1, report.getDeliveryCount());
        assertEquals(3_000L, report.getFetchFeesCentavos());
        assertEquals(0L, report.getDeliveryFeesCentavos());
        assertEquals(8_000L, report.getTotalCentavos());
    }

    @Test
    public void deliveryFeesAreSummed() {
        assertEquals(4_000L, SalesReport.of(mixedDay(), DEC_1).getDeliveryFeesCentavos());
    }

    @Test
    public void salesByProductGroupLinesAndSortByTotalDescending() {
        List<SalesReport.ProductSales> products = SalesReport.of(mixedDay(), DEC_1).getProducts();
        assertEquals(2, products.size());
        assertEquals(LineKind.REFILL, products.get(0).getKind());
        assertEquals("round5_purified", products.get(0).getRefId());
        assertEquals("Round 5 gal Purified", products.get(0).getName());
        assertEquals(7L, products.get(0).getQuantity());
        assertEquals(17_500L, products.get(0).getTotalCentavos());
        assertEquals(LineKind.ADDON, products.get(1).getKind());
        assertEquals("Cap", products.get(1).getName());
        assertEquals(1L, products.get(1).getQuantity());
        assertEquals(1_000L, products.get(1).getTotalCentavos());
    }

    @Test
    public void aRefillAndAnAddonWithTheSameIdAreDifferentProducts() {
        Order sale = ReportFixtures.order("x", Channel.WALK_IN, Fulfilment.PICKUP, OrderStatus.COMPLETED,
                PaymentStatus.PAID, PaymentMethod.CASH, manila("2026-12-01T10:00"), manila("2026-12-01T10:00"),
                0L, 0L, 0L,
                com.h2ok.prannsss.app.domain.model.OrderLine.of(LineKind.REFILL, "same", "A", 1, 100L),
                com.h2ok.prannsss.app.domain.model.OrderLine.of(LineKind.ADDON, "same", "B", 1, 200L));
        assertEquals(2, SalesReport.of(List.of(sale), DEC_1).getProducts().size());
    }

    @Test
    public void salesByPaymentMethodListsAllFourInOrderWithDemoFlags() {
        List<SalesReport.MethodSales> methods = SalesReport.of(mixedDay(), DEC_1).getMethods();
        assertEquals(4, methods.size());
        assertEquals(PaymentMethod.CASH, methods.get(0).getMethod());
        assertEquals(2, methods.get(0).getCount());
        assertEquals(14_500L, methods.get(0).getTotalCentavos());
        assertFalse(methods.get(0).isDemo());
        assertEquals(PaymentMethod.GCASH, methods.get(1).getMethod());
        assertEquals(1, methods.get(1).getCount());
        assertEquals(3_500L, methods.get(1).getTotalCentavos());
        assertTrue(methods.get(1).isDemo());
        assertEquals(PaymentMethod.MAYA, methods.get(2).getMethod());
        assertTrue(methods.get(2).isDemo());
        assertEquals(0, methods.get(2).getCount());
        assertEquals(PaymentMethod.UTANG, methods.get(3).getMethod());
        assertEquals(4_500L, methods.get(3).getTotalCentavos());
        assertFalse(methods.get(3).isDemo());
    }

    @Test
    public void methodTotalsAddUpToTheSalesTotal() {
        SalesReport report = SalesReport.of(mixedDay(), DEC_1);
        long sum = 0L;
        for (SalesReport.MethodSales m : report.getMethods()) {
            sum += m.getTotalCentavos();
        }
        assertEquals(report.getTotalCentavos(), sum);
        assertEquals(4_500L, report.getMethod(PaymentMethod.UTANG).getTotalCentavos());
    }

    @Test
    public void utangSalesCountAsSales() {
        SalesReport report = SalesReport.of(List.of(scheduledOnCredit("2026-12-01T10:00")), DEC_1);
        assertEquals(1, report.getOrderCount());
        assertEquals(4_500L, report.getTotalCentavos());
    }

    @Test
    public void depositsAreReportedSeparatelyAndNotCountedAsRevenue() {
        Order sale = ReportFixtures.order("d1", Channel.WALK_IN, Fulfilment.PICKUP, OrderStatus.COMPLETED,
                PaymentStatus.PAID, PaymentMethod.CASH, manila("2026-12-01T10:00"), manila("2026-12-01T10:00"),
                0L, 0L, 15_000L, refill(1));
        assertEquals(17_500L, sale.getTotalCentavos());
        SalesReport report = SalesReport.of(List.of(sale), DEC_1);
        assertEquals(2_500L, report.getTotalCentavos());
        assertEquals(15_000L, report.getDepositsCentavos());
        assertEquals(2_500L, report.getMethod(PaymentMethod.CASH).getTotalCentavos());
        assertEquals(2_500L, (long) report.getHourlyTotals().get(10));
        assertEquals(2_500L, report.getProducts().get(0).getTotalCentavos());
        assertEquals(2_500L, SalesReport.revenueOf(sale));
    }

    @Test
    public void voidedSalesAreExcludedFromTotalsAndListedSeparately() {
        Order sold = walkIn("v1", "2026-12-01T11:00", refill(2));
        List<Order> orders = new ArrayList<>(mixedDay());
        orders.add(voided(sold, "2026-12-01T12:00"));
        SalesReport report = SalesReport.of(orders, DEC_1);
        assertEquals(22_500L, report.getTotalCentavos());
        assertEquals(4, report.getOrderCount());
        assertEquals(1, report.getVoidedCount());
        assertEquals(5_000L, report.getVoidedTotalCentavos());
        assertEquals("v1", report.getVoidedOrders().get(0).getId());
        assertEquals(OrderStatus.VOIDED, report.getVoidedOrders().get(0).getStatus());
    }

    @Test
    public void aVoidIsListedInThePeriodItHappenedNotWhereTheSaleWas() {
        Order soldYesterday = voided(walkIn("v2", "2026-11-30T10:00", refill(1)), "2026-12-01T09:00");
        SalesReport december1 = SalesReport.of(List.of(soldYesterday), DEC_1);
        assertEquals(1, december1.getVoidedCount());
        assertEquals(0L, december1.getTotalCentavos());
        SalesReport november30 = SalesReport.of(List.of(soldYesterday), DEC_1.previous());
        assertEquals(0, november30.getVoidedCount());
        assertEquals(0, november30.getOrderCount());
    }

    @Test
    public void aSaleVoidedLaterIsNotInAnyTotalOnceItIsVoided() {
        Order voidedLater = voided(walkIn("v3", "2026-12-01T10:00", refill(1)), "2026-12-02T09:00");
        SalesReport report = SalesReport.of(List.of(voidedLater), DEC_1);
        assertEquals(0, report.getOrderCount());
        assertEquals(0, report.getVoidedCount());
    }

    @Test
    public void hourlyTotalsHave24BucketsInManilaHours() {
        List<Long> hourly = SalesReport.of(mixedDay(), DEC_1).getHourlyTotals();
        assertEquals(24, hourly.size());
        assertEquals(14_500L, (long) hourly.get(9));
        assertEquals(3_500L, (long) hourly.get(14));
        assertEquals(4_500L, (long) hourly.get(22));
        long others = 0L;
        for (int h = 0; h < 24; h++) {
            if (h != 9 && h != 14 && h != 22) {
                others += hourly.get(h);
            }
        }
        assertEquals(0L, others);
    }

    @Test
    public void aSaleJustAfterMidnightInManilaFallsInHourZero() {
        Order sale = walkIn("m1", "2026-12-01T00:00", refill(1));
        assertEquals(2_500L, (long) SalesReport.of(List.of(sale), DEC_1).getHourlyTotals().get(0));
    }

    @Test
    public void olderOrdersWithoutCompletedAtAreCountedThroughTheBackfill() {
        Order older = walkIn("o1", "2026-12-01T10:00", refill(1)).toBuilder().completedAt(null).build();
        assertEquals(1, SalesReport.of(List.of(older), DEC_1).getOrderCount());
        Order appOlder = appDelivery("a2", "2026-12-01T10:00", refill(1)).toBuilder().completedAt(null).build();
        assertEquals(1, SalesReport.of(List.of(appOlder), DEC_1).getOrderCount());
    }

    @Test
    public void aCompletedOrderWithNoTimeAnywhereIsNotCounted() {
        Order unknown = ReportFixtures.order("u1", Channel.APP, Fulfilment.PICKUP, OrderStatus.COMPLETED,
                PaymentStatus.PAID, PaymentMethod.CASH, manila("2026-12-01T08:00"), null, 0L, 0L, 0L, refill(1));
        assertEquals(0, SalesReport.of(List.of(unknown), DEC_1).getOrderCount());
    }

    @Test
    public void weekAndMonthRangesAddTheirDays() {
        List<Order> orders = List.of(
                walkIn("m1", "2026-12-01T10:00", refill(1)),
                walkIn("m2", "2026-12-31T23:59", refill(1)),
                walkIn("m3", "2027-01-01T00:00", refill(1)),
                walkIn("m4", "2026-11-30T23:59", refill(1)));
        assertEquals(2, SalesReport.of(orders, ReportRange.month(YearMonth.of(2026, 12))).getOrderCount());
        // The week of 2026-11-30 to 2026-12-06 holds m1 and m4.
        assertEquals(2, SalesReport.of(orders, ReportRange.week(LocalDate.of(2026, 12, 3))).getOrderCount());
    }

    @Test
    public void emptyInputGivesAZeroReportWithAllFourMethods() {
        SalesReport report = SalesReport.of(List.of(), DEC_1);
        assertEquals(0L, report.getTotalCentavos());
        assertEquals(0, report.getOrderCount());
        assertEquals(4, report.getMethods().size());
        assertEquals(24, report.getHourlyTotals().size());
        assertTrue(report.getProducts().isEmpty());
        assertEquals(DEC_1, report.getRange());
    }

    @Test
    public void equalInputsGiveEqualReports() {
        assertEquals(SalesReport.of(mixedDay(), DEC_1), SalesReport.of(mixedDay(), DEC_1));
        assertEquals(SalesReport.of(mixedDay(), DEC_1).hashCode(), SalesReport.of(mixedDay(), DEC_1).hashCode());
    }
}
