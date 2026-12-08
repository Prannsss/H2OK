package com.h2ok.prannsss.app.ui.owner.alerts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * One line of the Alerts list: a section header or an alert. Immutable; build the whole list with
 * {@link #listOf}.
 */
public final class AlertRow {

    /** What a row is. */
    public enum Kind {
        /** A section title. */
        HEADER,
        /** A new order waiting for the owner. */
        NEW_ORDER,
        /** An order the buyer cancelled today. */
        CANCELLED_ORDER,
        /** An item under its reorder level. */
        LOW_STOCK,
        /** A maintenance task that is overdue or due soon. */
        MAINTENANCE
    }

    private final Kind kind;
    private final int headerTitle;
    @Nullable
    private final Order order;
    @Nullable
    private final InventoryItem item;
    @Nullable
    private final OwnerAlerts.DueTask task;

    private AlertRow(Kind kind, int headerTitle, @Nullable Order order, @Nullable InventoryItem item,
            @Nullable OwnerAlerts.DueTask task) {
        this.kind = kind;
        this.headerTitle = headerTitle;
        this.order = order;
        this.item = item;
        this.task = task;
    }

    /**
     * Lays the alerts out as rows: New orders, Cancelled today, Low stock, Maintenance, each with a
     * header; a section with nothing in it is left out.
     *
     * @param alerts the alerts, required
     * @return the rows, empty when there are no alerts
     */
    @NonNull
    public static List<AlertRow> listOf(@NonNull OwnerAlerts alerts) {
        Objects.requireNonNull(alerts, "alerts");
        List<AlertRow> rows = new ArrayList<>();
        if (!alerts.getNewOrders().isEmpty()) {
            rows.add(header(R.string.owner_alerts_section_new_orders));
            for (Order order : alerts.getNewOrders()) {
                rows.add(new AlertRow(Kind.NEW_ORDER, 0, order, null, null));
            }
        }
        if (!alerts.getCancelledToday().isEmpty()) {
            rows.add(header(R.string.owner_alerts_section_cancelled));
            for (Order order : alerts.getCancelledToday()) {
                rows.add(new AlertRow(Kind.CANCELLED_ORDER, 0, order, null, null));
            }
        }
        if (!alerts.getLowStock().isEmpty()) {
            rows.add(header(R.string.owner_alerts_section_low_stock));
            for (InventoryItem item : alerts.getLowStock()) {
                rows.add(new AlertRow(Kind.LOW_STOCK, 0, null, item, null));
            }
        }
        if (!alerts.getMaintenance().isEmpty()) {
            rows.add(header(R.string.owner_alerts_section_maintenance));
            for (OwnerAlerts.DueTask task : alerts.getMaintenance()) {
                rows.add(new AlertRow(Kind.MAINTENANCE, 0, null, null, task));
            }
        }
        return List.copyOf(rows);
    }

    private static AlertRow header(@StringRes int title) {
        return new AlertRow(Kind.HEADER, title, null, null, null);
    }

    /**
     * Returns what the row is.
     *
     * @return the kind
     */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the title of a header row.
     *
     * @return a string resource, 0 for other rows
     */
    @StringRes
    public int getHeaderTitle() {
        return headerTitle;
    }

    /**
     * Returns the order of a NEW_ORDER or CANCELLED_ORDER row.
     *
     * @return the order, null for other rows
     */
    @Nullable
    public Order getOrder() {
        return order;
    }

    /**
     * Returns the item of a LOW_STOCK row.
     *
     * @return the item, null for other rows
     */
    @Nullable
    public InventoryItem getItem() {
        return item;
    }

    /**
     * Returns the task of a MAINTENANCE row.
     *
     * @return the task, null for other rows
     */
    @Nullable
    public OwnerAlerts.DueTask getTask() {
        return task;
    }

    /**
     * Returns a key that stays the same for the same alert, for list diffing.
     *
     * @return the key
     */
    @NonNull
    public String getKey() {
        switch (kind) {
            case HEADER:
                return "header:" + headerTitle;
            case NEW_ORDER:
            case CANCELLED_ORDER:
                return kind + ":" + Objects.requireNonNull(order, "order").getId();
            case LOW_STOCK:
                return kind + ":" + Objects.requireNonNull(item, "item").getId();
            default:
                return kind + ":" + Objects.requireNonNull(task, "task").getTask().getId();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AlertRow)) {
            return false;
        }
        AlertRow other = (AlertRow) o;
        return kind == other.kind && headerTitle == other.headerTitle && Objects.equals(order, other.order)
                && Objects.equals(item, other.item) && Objects.equals(task, other.task);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, headerTitle, order, item, task);
    }

    @Override
    public String toString() {
        return "AlertRow{" + getKey() + "}";
    }
}
