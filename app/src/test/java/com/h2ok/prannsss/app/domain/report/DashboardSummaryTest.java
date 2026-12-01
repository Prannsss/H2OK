package com.h2ok.prannsss.app.domain.report;

import static com.h2ok.prannsss.app.domain.report.ReportFixtures.item;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.manila;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.refill;
import static com.h2ok.prannsss.app.domain.report.ReportFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.order.OrderQueue;

import org.junit.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class DashboardSummaryTest {

    /** 1 December 2026, 10:00 in Manila. */
    private static final Clock CLOCK = Clock.fixed(manila("2026-12-01T10:00"), ZoneOffset.UTC);

    private static Order app(String id, OrderStatus status, PaymentStatus payment, Fulfilment fulfilment,
            String slotStartLocal, int qty) {
        long fee = fulfilment == Fulfilment.DELIVERY ? 2_000L : 0L;
        Order order = ReportFixtures.order(id, Channel.APP, fulfilment, status, payment, PaymentMethod.CASH,
                manila("2026-12-01T07:00"), null, fee, 0L, 0L, refill(qty));
        if (slotStartLocal != null) {
            Order.Builder b = order.toBuilder().slot(manila("2026-12-01T" + slotStartLocal),
                    manila("2026-12-01T" + slotStartLocal).plusSeconds(7_200));
            return b.build();
        }
        return order;
    }

    private static List<Order> busyDay() {
        List<Order> orders = new ArrayList<>();
        orders.add(walkIn("w1", "2026-12-01T09:00", refill(2)));
        orders.add(app("new1", OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.PICKUP, null, 1));
        orders.add(app("new2", OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "08:00", 1));
        orders.add(app("acc", OrderStatus.ACCEPTED, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "14:00", 2));
        orders.add(app("out", OrderStatus.OUT_FOR_DELIVERY, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "11:00", 1));
        orders.add(app("prep", OrderStatus.PREPARING, PaymentStatus.UNPAID, Fulfilment.DELIVERY, "16:00", 1));
        orders.add(app("ready", OrderStatus.READY_FOR_PICKUP, PaymentStatus.UNPAID, Fulfilment.PICKUP, null, 1));
        return orders;
    }

    @Test
    public void todaysSalesComeFromTheCompletedSalesOfTodayInManila() {
        List<Order> orders = new ArrayList<>(busyDay());
        orders.add(walkIn("edgeIn", "2026-12-01T00:00", refill(1)));
        orders.add(walkIn("edgeOut", "2026-11-30T23:59", refill(1)));
        DashboardSummary summary = DashboardSummary.of(orders, List.of(), CLOCK, 3);
        assertEquals(LocalDate.of(2026, 12, 1), summary.getToday());
        assertEquals(7_500L, summary.getTodayTotalCentavos());
        assertEquals(3L, summary.getTodayRefillCount());
        assertEquals(0, summary.getTodayDeliveryCount());
        assertEquals(24, summary.getHourlyTotals().size());
        assertEquals(5_000L, (long) summary.getHourlyTotals().get(9));
        assertEquals(2_500L, (long) summary.getHourlyTotals().get(0));
    }

    @Test
    public void todaysSalesIgnoreVoidedSales() {
        Order sale = walkIn("w2", "2026-12-01T09:30", refill(1));
        Order voided = ReportFixtures.voided(sale, "2026-12-01T09:45");
        DashboardSummary summary = DashboardSummary.of(List.of(voided), List.of(), CLOCK, 3);
        assertEquals(0L, summary.getTodayTotalCentavos());
        assertEquals(1, summary.getSales().getVoidedCount());
    }

    @Test
    public void todaysDeliveriesCountCompletedDeliveryOrders() {
        Order done = ReportFixtures.appDelivery("a1", "2026-12-01T09:00", refill(1));
        DashboardSummary summary = DashboardSummary.of(List.of(done), List.of(), CLOCK, 3);
        assertEquals(1, summary.getTodayDeliveryCount());
        assertEquals(4_500L, summary.getTodayTotalCentavos());
    }

    @Test
    public void newTileCountsPendingAppOrdersLikeTheOrdersTab() {
        List<Order> orders = busyDay();
        DashboardSummary summary = DashboardSummary.of(orders, List.of(), CLOCK, 3);
        assertEquals(2, summary.getNewCount());
        assertEquals(OrderQueue.of(orders, CLOCK.instant()).count(OrderQueue.Segment.NEW), summary.getNewCount());
    }

    @Test
    public void walkInSalesAreNeverNewOrOut() {
        DashboardSummary summary = DashboardSummary.of(List.of(walkIn("w1", "2026-12-01T09:00", refill(1))),
                List.of(), CLOCK, 3);
        assertEquals(0, summary.getNewCount());
        assertEquals(0, summary.getOutNowCount());
    }

    @Test
    public void outNowCountsOrdersOutForDelivery() {
        assertEquals(1, DashboardSummary.of(busyDay(), List.of(), CLOCK, 3).getOutNowCount());
    }

    @Test
    public void unpaidIsCashStillDueOnAcceptedOpenOrdersPlusTodaysUtangSales() {
        List<Order> orders = new ArrayList<>(busyDay());
        // today's completed utang sale: 2500 + 2000 delivery fee
        orders.add(ReportFixtures.order("sched_s1_20261201", Channel.SCHEDULE, Fulfilment.DELIVERY,
                OrderStatus.COMPLETED, PaymentStatus.ON_CREDIT, PaymentMethod.UTANG, manila("2026-12-01T06:00"),
                manila("2026-12-01T09:00"), 2_000L, 0L, 0L, refill(1)));
        // A paid demo order and a PENDING order are not owed.
        orders.add(ReportFixtures.order("gc", Channel.APP, Fulfilment.PICKUP, OrderStatus.ACCEPTED,
                PaymentStatus.PAID, PaymentMethod.GCASH, manila("2026-12-01T07:00"), null, 0L, 0L, 0L, refill(5)));
        DashboardSummary summary = DashboardSummary.of(orders, List.of(), CLOCK, 3);
        // acc 5000+2000, out 2500+2000, prep 2500+2000, ready 2500, utang 4500
        assertEquals(7_000L + 4_500L + 4_500L + 2_500L + 4_500L, summary.getUnpaidCentavos());
    }

    @Test
    public void paidCashSalesAreNotUnpaid() {
        DashboardSummary summary = DashboardSummary.of(List.of(walkIn("w1", "2026-12-01T09:00", refill(2))),
                List.of(), CLOCK, 3);
        assertEquals(0L, summary.getUnpaidCentavos());
    }

    @Test
    public void yesterdaysUtangSaleIsNotInTodaysUnpaid() {
        Order old = ReportFixtures.order("sched_s1_20261130", Channel.SCHEDULE, Fulfilment.DELIVERY,
                OrderStatus.COMPLETED, PaymentStatus.ON_CREDIT, PaymentMethod.UTANG, manila("2026-11-30T06:00"),
                manila("2026-11-30T09:00"), 2_000L, 0L, 0L, refill(1));
        assertEquals(0L, DashboardSummary.of(List.of(old), List.of(), CLOCK, 3).getUnpaidCentavos());
    }

    @Test
    public void lowStockListsOnlyItemsUnderTheirLevel() {
        InventoryItem low = item("caps", "Caps", 3, 10);
        InventoryItem fine = item("seals", "Seals", 50, 10);
        InventoryItem noLevel = item("misc", "Misc", 0, 0);
        InventoryItem atLevel = item("lids", "Lids", 10, 10);
        DashboardSummary summary = DashboardSummary.of(List.of(), List.of(low, fine, noLevel, atLevel), CLOCK, 3);
        assertEquals(List.of(low), summary.getLowStockItems());
    }

    @Test
    public void nextDeliveriesAreAcceptedUndeliveredOrdersSortedBySlotStart() {
        List<DashboardSummary.NextDelivery> next = DashboardSummary.of(busyDay(), List.of(), CLOCK, 10)
                .getNextDeliveries();
        assertEquals(3, next.size());
        assertEquals("out", next.get(0).getOrderId());
        assertEquals("acc", next.get(1).getOrderId());
        assertEquals("prep", next.get(2).getOrderId());
        assertEquals(manila("2026-12-01T11:00"), next.get(0).getSlotStart());
        assertEquals(manila("2026-12-01T13:00"), next.get(0).getSlotEnd());
    }

    @Test
    public void nextDeliveriesRespectTheLimit() {
        assertEquals(2, DashboardSummary.of(busyDay(), List.of(), CLOCK, 2).getNextDeliveries().size());
        assertEquals("out", DashboardSummary.of(busyDay(), List.of(), CLOCK, 1).getNextDeliveries().get(0)
                .getOrderId());
        assertTrue(DashboardSummary.of(busyDay(), List.of(), CLOCK, 0).getNextDeliveries().isEmpty());
    }

    @Test
    public void aNextDeliveryCarriesCustomerItemsAndLandmark() {
        DashboardSummary.NextDelivery d = DashboardSummary.of(busyDay(), List.of(), CLOCK, 1).getNextDeliveries()
                .get(0);
        assertEquals("Ana Reyes", d.getCustomerName());
        assertEquals("1 x Round 5 gal Purified", d.getItemSummary());
        assertEquals("Blue gate", d.getLandmark());
        assertEquals(busyDay().get(4).getNumber().getValue(), d.getOrderNumber());
    }

    @Test
    public void itemSummaryJoinsEveryLine() {
        Order order = ReportFixtures.order("multi", Channel.APP, Fulfilment.DELIVERY, OrderStatus.ACCEPTED,
                PaymentStatus.UNPAID, PaymentMethod.CASH, manila("2026-12-01T07:00"), null, 2_000L, 0L, 0L,
                refill(2), ReportFixtures.cap(1));
        DashboardSummary.NextDelivery d = DashboardSummary.of(List.of(order), List.of(), CLOCK, 1)
                .getNextDeliveries().get(0);
        assertEquals("2 x Round 5 gal Purified, 1 x Cap", d.getItemSummary());
    }

    @Test
    public void ordersWithoutASlotOrPickupOrdersAreNotNextDeliveries() {
        Order pickup = app("p", OrderStatus.ACCEPTED, PaymentStatus.UNPAID, Fulfilment.PICKUP, null, 1);
        assertTrue(DashboardSummary.of(List.of(pickup), List.of(), CLOCK, 5).getNextDeliveries().isEmpty());
    }

    @Test
    public void aQuietDayIsAllZero() {
        DashboardSummary summary = DashboardSummary.of(List.of(), List.of(), CLOCK, 3);
        assertEquals(0L, summary.getTodayTotalCentavos());
        assertEquals(0, summary.getNewCount());
        assertEquals(0, summary.getOutNowCount());
        assertEquals(0L, summary.getUnpaidCentavos());
        assertTrue(summary.getLowStockItems().isEmpty());
        assertTrue(summary.getNextDeliveries().isEmpty());
    }

    @Test
    public void aNegativeLimitIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> DashboardSummary.of(List.of(), List.of(), CLOCK, -1));
    }
}
