package com.h2ok.prannsss.app.domain.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class OwnerAlertsTest {

    /** 1 December 2026, 10:30 in Manila. */
    private static final Instant NOW = DashboardFixtures.NOW;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private static Order pending(String id, String createdAt) {
        Order base = DashboardFixtures.appOrder(id, OrderStatus.PENDING, PaymentStatus.UNPAID,
                Fulfilment.PICKUP, null, 1, "Maria", null);
        Instant at = DashboardFixtures.manila(createdAt);
        return base.toBuilder().createdAt(at)
                .statusHistory(List.of(new com.h2ok.prannsss.app.domain.model.StatusChange(OrderStatus.PENDING, at)))
                .build();
    }

    private static Order cancelledAt(String id, Instant at) {
        return pending(id, "2026-11-30T08:00").cancelled(at);
    }

    private static MaintenanceTask task(String id, String name, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(id).name(name).intervalDays(30).nextDue(nextDue)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    private static OwnerAlerts of(List<Order> orders, List<InventoryItem> items, List<MaintenanceTask> tasks) {
        return OwnerAlerts.of(orders, items, tasks, NOW);
    }

    @Test
    public void nothingToShowIsEmptyWithABadgeOfZero() {
        OwnerAlerts alerts = of(List.of(), DashboardFixtures.fineItems(), List.of());
        assertTrue(alerts.isEmpty());
        assertEquals(0, alerts.getBadgeCount());
        assertTrue(alerts.getNewOrders().isEmpty());
        assertTrue(alerts.getCancelledToday().isEmpty());
        assertTrue(alerts.getLowStock().isEmpty());
        assertTrue(alerts.getMaintenance().isEmpty());
    }

    @Test
    public void badgeCountsNewOrdersLowStockAndMaintenanceButNotCancelled() {
        List<Order> orders = new ArrayList<>(List.of(pending("p1", "2026-12-01T09:00"),
                pending("p2", "2026-12-01T10:00")));
        orders.add(cancelledAt("c1", DashboardFixtures.manila("2026-12-01T09:30")));
        orders.add(DashboardFixtures.walkIn("w1", "2026-12-01T08:00", 2));
        List<MaintenanceTask> tasks = List.of(task("t1", "Filter", TODAY.minusDays(2)),
                task("t2", "Tank wash", TODAY.plusDays(2)), task("t3", "Lamp", TODAY.plusDays(20)));

        OwnerAlerts alerts = of(orders, DashboardFixtures.lowItems(), tasks);

        assertEquals(2, alerts.getNewOrders().size());
        assertEquals(1, alerts.getCancelledToday().size());
        assertEquals(2, alerts.getLowStock().size());
        assertEquals(2, alerts.getMaintenance().size());
        assertEquals(2 + 2 + 2, alerts.getBadgeCount());
        assertFalse(alerts.isEmpty());
    }

    @Test
    public void onlyCancelledOrdersAreInformationAndLeaveTheBadgeAtZero() {
        OwnerAlerts alerts = of(List.of(cancelledAt("c1", DashboardFixtures.manila("2026-12-01T09:30"))),
                List.of(), List.of());
        assertFalse(alerts.isEmpty());
        assertEquals(0, alerts.getBadgeCount());
    }

    @Test
    public void newOrdersAreOldestFirstAndWalkInSalesAreIgnored() {
        OwnerAlerts alerts = of(List.of(pending("late", "2026-12-01T10:00"), pending("early", "2026-12-01T07:00"),
                DashboardFixtures.walkIn("w1", "2026-12-01T08:00", 2)), List.of(), List.of());
        assertEquals("early", alerts.getNewOrders().get(0).getId());
        assertEquals("late", alerts.getNewOrders().get(1).getId());
        assertEquals(2, alerts.getNewOrders().size());
    }

    @Test
    public void acceptedOrdersAreNotAlerts() {
        Order accepted = DashboardFixtures.appOrder("a1", OrderStatus.ACCEPTED, PaymentStatus.UNPAID,
                Fulfilment.PICKUP, null, 1, "Ana", null);
        assertTrue(of(List.of(accepted), List.of(), List.of()).isEmpty());
    }

    @Test
    public void cancelledTodayStartsAtMidnightInManilaNotUtc() {
        Instant justBefore = DashboardFixtures.manila("2026-11-30T23:59:59");
        Instant midnight = DashboardFixtures.manila("2026-12-01T00:00");
        assertEquals("16:00 UTC is midnight in Manila", Instant.parse("2026-11-30T16:00:00Z"), midnight);

        OwnerAlerts alerts = of(List.of(cancelledAt("yesterday", justBefore), cancelledAt("today", midnight)),
                List.of(), List.of());

        assertEquals(1, alerts.getCancelledToday().size());
        assertEquals("today", alerts.getCancelledToday().get(0).getId());
    }

    @Test
    public void cancelledTodayEndsAtTheNextManilaMidnight() {
        Instant lastMoment = DashboardFixtures.manila("2026-12-01T23:59:59");
        Order order = cancelledAt("c1", lastMoment);
        assertEquals(1, OwnerAlerts.of(List.of(order), List.of(), List.of(), lastMoment).getCancelledToday().size());
        Instant nextDay = DashboardFixtures.manila("2026-12-02T00:00");
        assertTrue(OwnerAlerts.of(List.of(order), List.of(), List.of(), nextDay).getCancelledToday().isEmpty());
    }

    @Test
    public void cancelledOrdersAreLatestFirst() {
        OwnerAlerts alerts = of(List.of(cancelledAt("a", DashboardFixtures.manila("2026-12-01T08:00")),
                cancelledAt("b", DashboardFixtures.manila("2026-12-01T09:45"))), List.of(), List.of());
        assertEquals("b", alerts.getCancelledToday().get(0).getId());
        assertEquals("a", alerts.getCancelledToday().get(1).getId());
    }

    @Test
    public void lowStockIsByNameAndFineItemsAreLeftOut() {
        OwnerAlerts alerts = of(List.of(), List.of(DashboardFixtures.item("z", "Seals", 1, 10),
                DashboardFixtures.item("ok", "Gallons", 50, 10), DashboardFixtures.item("a", "caps", 0, 10),
                DashboardFixtures.item("zero", "No reorder", 0, 0)), List.of());
        assertEquals(2, alerts.getLowStock().size());
        assertEquals("caps", alerts.getLowStock().get(0).getName());
        assertEquals("Seals", alerts.getLowStock().get(1).getName());
    }

    @Test
    public void maintenanceIsMostOverdueFirstAndOnlyDueSoonOrLateIsListed() {
        OwnerAlerts alerts = of(List.of(), List.of(), List.of(
                task("soon", "Soon", TODAY.plusDays(3)),
                task("today", "Today", TODAY),
                task("late5", "Late five", TODAY.minusDays(5)),
                task("late1", "Late one", TODAY.minusDays(1)),
                task("far", "Far", TODAY.plusDays(4))));

        List<OwnerAlerts.DueTask> due = alerts.getMaintenance();
        assertEquals(4, due.size());
        assertEquals("late5", due.get(0).getTask().getId());
        assertEquals("late1", due.get(1).getTask().getId());
        assertEquals("today", due.get(2).getTask().getId());
        assertEquals("soon", due.get(3).getTask().getId());
        assertEquals(DueStatus.OVERDUE, due.get(0).getStatus());
        assertEquals(-5, due.get(0).getDaysUntilDue());
        assertEquals(DueStatus.DUE_SOON, due.get(2).getStatus());
        assertEquals(0, due.get(2).getDaysUntilDue());
        assertEquals(3, due.get(3).getDaysUntilDue());
    }

    @Test
    public void theListsCannotBeChanged() {
        OwnerAlerts alerts = of(List.of(pending("p1", "2026-12-01T09:00")), DashboardFixtures.lowItems(),
                List.of(task("t1", "Filter", TODAY)));
        assertThrows(UnsupportedOperationException.class, () -> alerts.getNewOrders().clear());
        assertThrows(UnsupportedOperationException.class, () -> alerts.getLowStock().clear());
        assertThrows(UnsupportedOperationException.class, () -> alerts.getMaintenance().clear());
        assertThrows(UnsupportedOperationException.class, () -> alerts.getCancelledToday().clear());
    }

    @Test
    public void sameInputsGiveEqualAlerts() {
        Order order = pending("p1", "2026-12-01T09:00");
        OwnerAlerts a = of(List.of(order), List.of(), List.of());
        OwnerAlerts b = of(List.of(order), List.of(), List.of());
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertEquals(NOW, a.getNow());
    }
}
