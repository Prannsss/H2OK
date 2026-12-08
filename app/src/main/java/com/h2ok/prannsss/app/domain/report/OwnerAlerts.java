package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.OrderQueue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The owner's live alerts, worked out from the current orders, inventory and maintenance tasks;
 * nothing about them is stored. Immutable.
 *
 * <ul>
 *   <li><b>New orders</b>: buyer orders (app and scheduled) still PENDING, oldest first.</li>
 *   <li><b>Cancelled today</b>: buyer orders the buyer cancelled today (station day), latest
 *       first. Informational: not counted in the badge.</li>
 *   <li><b>Low stock</b>: items under their reorder level, by name.</li>
 *   <li><b>Maintenance</b>: tasks that are overdue or due soon, most overdue first.</li>
 * </ul>
 *
 * The badge count is new orders plus low stock plus maintenance.
 */
public final class OwnerAlerts {

    /** A maintenance task that needs attention, with how late or close it is. */
    public static final class DueTask {
        private final MaintenanceTask task;
        private final DueStatus status;
        private final long daysUntilDue;

        private DueTask(MaintenanceTask task, DueStatus status, long daysUntilDue) {
            this.task = task;
            this.status = status;
            this.daysUntilDue = daysUntilDue;
        }

        /**
         * Returns the task.
         *
         * @return the task
         */
        @NonNull
        public MaintenanceTask getTask() {
            return task;
        }

        /**
         * Returns how urgent the task is.
         *
         * @return OVERDUE or DUE_SOON
         */
        @NonNull
        public DueStatus getStatus() {
            return status;
        }

        /**
         * Returns the days from today to the due date.
         *
         * @return negative when overdue, 0 when due today
         */
        public long getDaysUntilDue() {
            return daysUntilDue;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof DueTask)) {
                return false;
            }
            DueTask other = (DueTask) o;
            return daysUntilDue == other.daysUntilDue && status == other.status && task.equals(other.task);
        }

        @Override
        public int hashCode() {
            return Objects.hash(task, status, daysUntilDue);
        }

        @Override
        public String toString() {
            return "DueTask{" + task.getName() + ", " + status + ", " + daysUntilDue + "}";
        }
    }

    private final Instant now;
    private final List<Order> newOrders;
    private final List<Order> cancelledToday;
    private final List<InventoryItem> lowStock;
    private final List<DueTask> maintenance;

    private OwnerAlerts(Instant now, List<Order> newOrders, List<Order> cancelledToday,
            List<InventoryItem> lowStock, List<DueTask> maintenance) {
        this.now = now;
        this.newOrders = List.copyOf(newOrders);
        this.cancelledToday = List.copyOf(cancelledToday);
        this.lowStock = List.copyOf(lowStock);
        this.maintenance = List.copyOf(maintenance);
    }

    /**
     * Works out the alerts in the Philippine station zone.
     *
     * @param orders the order queue (any status; walk-in sales are ignored), required
     * @param items the inventory items, required
     * @param tasks the maintenance tasks, required
     * @param now the current moment, required
     * @return the alerts
     */
    @NonNull
    public static OwnerAlerts of(@NonNull List<Order> orders, @NonNull List<InventoryItem> items,
            @NonNull List<MaintenanceTask> tasks, @NonNull Instant now) {
        return of(orders, items, tasks, now, OrderQueue.STATION_ZONE);
    }

    /**
     * Works out the alerts.
     *
     * @param orders the order queue (any status; walk-in sales are ignored), required
     * @param items the inventory items, required
     * @param tasks the maintenance tasks, required
     * @param now the current moment, required
     * @param zone the zone that decides what "today" is, required
     * @return the alerts
     */
    @NonNull
    public static OwnerAlerts of(@NonNull List<Order> orders, @NonNull List<InventoryItem> items,
            @NonNull List<MaintenanceTask> tasks, @NonNull Instant now, @NonNull ZoneId zone) {
        Objects.requireNonNull(orders, "orders");
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(zone, "zone");
        LocalDate today = now.atZone(zone).toLocalDate();

        List<Order> pending = new ArrayList<>();
        List<Order> cancelled = new ArrayList<>();
        for (Order order : orders) {
            if (!order.getChannel().isBuyerOrder()) {
                continue;
            }
            if (order.getStatus() == OrderStatus.PENDING) {
                pending.add(order);
            } else if (order.getStatus() == OrderStatus.CANCELLED
                    && cancelledAt(order).atZone(zone).toLocalDate().equals(today)) {
                cancelled.add(order);
            }
        }
        pending.sort(Comparator.comparing(Order::getCreatedAt).thenComparing(Order::getId));
        cancelled.sort(Comparator.comparing(OwnerAlerts::cancelledAt).reversed().thenComparing(Order::getId));

        List<InventoryItem> low = new ArrayList<>();
        for (InventoryItem item : items) {
            if (item.isLow()) {
                low.add(item);
            }
        }
        low.sort(Comparator.comparing(InventoryItem::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(InventoryItem::getId));

        List<DueTask> due = new ArrayList<>();
        for (MaintenanceTask task : tasks) {
            DueStatus status = DueStatus.of(task, today);
            if (status == DueStatus.OVERDUE || status == DueStatus.DUE_SOON) {
                due.add(new DueTask(task, status, ChronoUnit.DAYS.between(today, task.getNextDue())));
            }
        }
        due.sort(Comparator.comparing((DueTask d) -> d.getTask().getNextDue())
                .thenComparing(d -> d.getTask().getName(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(d -> d.getTask().getId()));
        return new OwnerAlerts(now, pending, cancelled, low, due);
    }

    private static Instant cancelledAt(Order order) {
        Instant at = order.getCancelledAt();
        return at == null ? OrderQueue.finishedAt(order) : at;
    }

    /**
     * Returns when the alerts were worked out, the moment ages are measured from.
     *
     * @return the moment
     */
    @NonNull
    public Instant getNow() {
        return now;
    }

    /**
     * Returns the pending buyer orders, oldest first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getNewOrders() {
        return newOrders;
    }

    /**
     * Returns the buyer orders cancelled today, latest first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getCancelledToday() {
        return cancelledToday;
    }

    /**
     * Returns the items under their reorder level, by name.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<InventoryItem> getLowStock() {
        return lowStock;
    }

    /**
     * Returns the overdue and due-soon tasks, most overdue first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<DueTask> getMaintenance() {
        return maintenance;
    }

    /**
     * Returns the number that needs action: new orders, low stock and maintenance. Cancelled
     * orders are information only and are not counted.
     *
     * @return the badge count
     */
    public int getBadgeCount() {
        return newOrders.size() + lowStock.size() + maintenance.size();
    }

    /**
     * Tells whether there is nothing to show in any section.
     *
     * @return true when all four sections are empty
     */
    public boolean isEmpty() {
        return newOrders.isEmpty() && cancelledToday.isEmpty() && lowStock.isEmpty() && maintenance.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OwnerAlerts)) {
            return false;
        }
        OwnerAlerts other = (OwnerAlerts) o;
        return now.equals(other.now) && newOrders.equals(other.newOrders)
                && cancelledToday.equals(other.cancelledToday) && lowStock.equals(other.lowStock)
                && maintenance.equals(other.maintenance);
    }

    @Override
    public int hashCode() {
        return Objects.hash(now, newOrders, cancelledToday, lowStock, maintenance);
    }

    @Override
    public String toString() {
        return "OwnerAlerts{new=" + newOrders.size() + ", cancelled=" + cancelledToday.size()
                + ", low=" + lowStock.size() + ", maintenance=" + maintenance.size() + "}";
    }
}
