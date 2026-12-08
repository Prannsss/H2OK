package com.h2ok.prannsss.app.ui.owner.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AlertRowTest {

    private static Order pending(String id) {
        return DashboardFixtures.appOrder(id, OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.PICKUP, null,
                1, "Maria", null);
    }

    @Test
    public void noAlertsGiveNoRows() {
        assertTrue(AlertRow.listOf(OwnerAlerts.of(List.of(), List.of(), List.of(), DashboardFixtures.NOW)).isEmpty());
    }

    @Test
    public void sectionsComeInOrderEachWithAHeaderAndEmptyOnesAreLeftOut() {
        Order cancelled = pending("c1").cancelled(DashboardFixtures.manila("2026-12-01T09:00"));
        MaintenanceTask task = new MaintenanceTask.Builder().id("t1").name("Filter").intervalDays(30)
                .nextDue(LocalDate.of(2026, 11, 29)).createdAt(DashboardFixtures.NOW)
                .updatedAt(DashboardFixtures.NOW).build();
        OwnerAlerts alerts = OwnerAlerts.of(List.of(pending("p1"), cancelled), DashboardFixtures.lowItems(),
                List.of(task), DashboardFixtures.NOW);

        List<AlertRow.Kind> kinds = new ArrayList<>();
        for (AlertRow row : AlertRow.listOf(alerts)) {
            kinds.add(row.getKind());
        }
        assertEquals(List.of(AlertRow.Kind.HEADER, AlertRow.Kind.NEW_ORDER, AlertRow.Kind.HEADER,
                AlertRow.Kind.CANCELLED_ORDER, AlertRow.Kind.HEADER, AlertRow.Kind.LOW_STOCK,
                AlertRow.Kind.LOW_STOCK, AlertRow.Kind.HEADER, AlertRow.Kind.MAINTENANCE), kinds);

        OwnerAlerts onlyStock = OwnerAlerts.of(List.of(), DashboardFixtures.lowItems(), List.of(),
                DashboardFixtures.NOW);
        assertEquals(3, AlertRow.listOf(onlyStock).size());
    }

    @Test
    public void rowsHaveDistinctStableKeys() {
        OwnerAlerts alerts = OwnerAlerts.of(List.of(pending("p1"), pending("p2")), DashboardFixtures.lowItems(),
                List.of(), DashboardFixtures.NOW);
        List<AlertRow> rows = AlertRow.listOf(alerts);
        assertEquals(rows.size(), rows.stream().map(AlertRow::getKey).distinct().count());
        assertEquals(rows, AlertRow.listOf(alerts));
    }
}
