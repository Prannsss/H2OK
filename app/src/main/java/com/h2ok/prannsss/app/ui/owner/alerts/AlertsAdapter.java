package com.h2ok.prannsss.app.ui.owner.alerts;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemAlertHeaderBinding;
import com.h2ok.prannsss.app.databinding.ItemAlertRowBinding;
import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;
import com.h2ok.prannsss.app.ui.buyer.inbox.InboxTexts;
import com.h2ok.prannsss.app.ui.owner.inventory.QuantityFormat;

import java.time.Instant;
import java.util.Objects;

/** The Alerts list: section headers and one tappable card per alert. */
public class AlertsAdapter extends ListAdapter<AlertRow, RecyclerView.ViewHolder> {

    /** Called when an alert row is tapped. */
    @FunctionalInterface
    public interface OnRowClickListener {
        /**
         * Handles the tap.
         *
         * @param row the tapped row, never a header
         */
        void onRowClick(@NonNull AlertRow row);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ALERT = 1;

    private static final DiffUtil.ItemCallback<AlertRow> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull AlertRow oldItem, @NonNull AlertRow newItem) {
            return oldItem.getKey().equals(newItem.getKey());
        }

        @Override
        public boolean areContentsTheSame(@NonNull AlertRow oldItem, @NonNull AlertRow newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final OnRowClickListener listener;
    private Instant now = Instant.EPOCH;

    /**
     * Creates an empty adapter.
     *
     * @param listener called when an alert is tapped, required
     */
    public AlertsAdapter(@NonNull OnRowClickListener listener) {
        super(DIFF);
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    /**
     * Shows the alerts.
     *
     * @param alerts the alerts, required
     */
    public void submit(@NonNull OwnerAlerts alerts) {
        Objects.requireNonNull(alerts, "alerts");
        this.now = alerts.getNow();
        submitList(AlertRow.listOf(alerts));
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).getKind() == AlertRow.Kind.HEADER ? TYPE_HEADER : TYPE_ALERT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemAlertHeaderBinding.inflate(inflater, parent, false));
        }
        return new AlertHolder(ItemAlertRowBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        AlertRow row = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).binding.alertHeaderText.setText(row.getHeaderTitle());
        } else {
            ((AlertHolder) holder).bind(row, now, listener);
        }
    }

    /** A section header. */
    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        private final ItemAlertHeaderBinding binding;

        HeaderHolder(ItemAlertHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    /** One alert card. */
    private static final class AlertHolder extends RecyclerView.ViewHolder {
        private final ItemAlertRowBinding binding;

        AlertHolder(ItemAlertRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(AlertRow row, Instant now, OnRowClickListener listener) {
            Context context = binding.getRoot().getContext();
            String title;
            String subtitle;
            int icon;
            switch (row.getKind()) {
                case NEW_ORDER:
                    title = orderTitle(context, Objects.requireNonNull(row.getOrder(), "order"));
                    subtitle = InboxTexts.age(context, row.getOrder().getCreatedAt(), now);
                    icon = R.drawable.ic_receipt;
                    break;
                case CANCELLED_ORDER:
                    title = orderTitle(context, Objects.requireNonNull(row.getOrder(), "order"));
                    Instant at = row.getOrder().getCancelledAt() != null
                            ? row.getOrder().getCancelledAt() : row.getOrder().getCreatedAt();
                    subtitle = context.getString(R.string.owner_alerts_cancelled_subtitle,
                            InboxTexts.age(context, at, now));
                    icon = R.drawable.ic_receipt;
                    break;
                case LOW_STOCK:
                    InventoryItem item = Objects.requireNonNull(row.getItem(), "item");
                    title = item.getName();
                    subtitle = context.getString(R.string.owner_alerts_stock_subtitle,
                            QuantityFormat.withUnit(item.getOnHand(), item.getUnit()),
                            QuantityFormat.withUnit(item.getReorderLevel(), item.getUnit()));
                    icon = R.drawable.ic_inventory_warning;
                    break;
                default:
                    OwnerAlerts.DueTask due = Objects.requireNonNull(row.getTask(), "task");
                    title = due.getTask().getName();
                    subtitle = dueText(context, due);
                    icon = R.drawable.ic_build;
                    break;
            }
            binding.alertRowIcon.setImageResource(icon);
            binding.alertRowTitle.setText(title);
            binding.alertRowSubtitle.setText(subtitle);
            binding.alertRowCard.setContentDescription(context.getString(
                    R.string.owner_alerts_row_description, title, subtitle));
            binding.alertRowCard.setOnClickListener(v -> listener.onRowClick(row));
        }

        private static String orderTitle(Context context, Order order) {
            String name = order.getCustomerName();
            String customer = name == null || name.isEmpty()
                    ? context.getString(R.string.owner_alerts_customer_fallback) : name;
            return context.getString(R.string.owner_alerts_order_title, order.getNumber().getValue(), customer);
        }

        private static String dueText(Context context, OwnerAlerts.DueTask due) {
            long days = due.getDaysUntilDue();
            if (due.getStatus() == DueStatus.OVERDUE) {
                int overdue = (int) -days;
                return context.getResources().getQuantityString(R.plurals.owner_alerts_overdue_days,
                        overdue, overdue);
            }
            if (days == 0) {
                return context.getString(R.string.owner_alerts_due_today);
            }
            return context.getResources().getQuantityString(R.plurals.owner_alerts_due_in_days,
                    (int) days, (int) days);
        }
    }
}
