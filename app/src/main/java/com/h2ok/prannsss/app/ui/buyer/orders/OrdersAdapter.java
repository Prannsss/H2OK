package com.h2ok.prannsss.app.ui.buyer.orders;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemBuyerOrderBinding;
import com.h2ok.prannsss.app.databinding.ItemBuyerOrdersEmptyBinding;
import com.h2ok.prannsss.app.databinding.ItemBuyerOrdersHeaderBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.owner.sales.SaleItemSummary;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The Orders list: an "In progress" section, a "Past" section and an empty note. */
public class OrdersAdapter extends ListAdapter<Object, RecyclerView.ViewHolder> {

    /** Called when an order row is tapped. */
    @FunctionalInterface
    public interface OnOrderClickListener {
        /**
         * Opens the order.
         *
         * @param order the tapped order
         */
        void onOrderClick(@NonNull Order order);
    }

    /** Called when the Reorder action of a row is tapped. */
    @FunctionalInterface
    public interface OnReorderClickListener {
        /**
         * Repeats the order.
         *
         * @param order the order to repeat
         */
        void onReorderClick(@NonNull Order order);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;
    private static final int TYPE_EMPTY = 2;

    private static final DiffUtil.ItemCallback<Object> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Object oldItem, @NonNull Object newItem) {
            if (oldItem instanceof Order && newItem instanceof Order) {
                return ((Order) oldItem).getId().equals(((Order) newItem).getId());
            }
            return Objects.equals(oldItem, newItem);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Object oldItem, @NonNull Object newItem) {
            return Objects.equals(oldItem, newItem);
        }
    };

    /** A section title in the item list. */
    private enum Header {
        IN_PROGRESS(R.string.buyer_orders_in_progress),
        PAST(R.string.buyer_orders_past);

        @StringRes
        private final int title;

        Header(@StringRes int title) {
            this.title = title;
        }
    }

    /** Marks the empty note in the item list. */
    private enum EmptyMarker { INSTANCE }

    private final OnOrderClickListener orderListener;
    private final OnReorderClickListener reorderListener;

    /**
     * Creates an empty adapter.
     *
     * @param orderListener called when a row is tapped
     * @param reorderListener called when a row's Reorder action is tapped
     */
    public OrdersAdapter(@NonNull OnOrderClickListener orderListener,
            @NonNull OnReorderClickListener reorderListener) {
        super(DIFF);
        this.orderListener = Objects.requireNonNull(orderListener, "orderListener");
        this.reorderListener = Objects.requireNonNull(reorderListener, "reorderListener");
    }

    /**
     * Shows the sections.
     *
     * @param orders the buyer's orders, split in two
     */
    public void submit(@NonNull OrdersList orders) {
        Objects.requireNonNull(orders, "orders");
        List<Object> items = new ArrayList<>();
        if (orders.isEmpty()) {
            items.add(EmptyMarker.INSTANCE);
        }
        if (!orders.getInProgress().isEmpty()) {
            items.add(Header.IN_PROGRESS);
            items.addAll(orders.getInProgress());
        }
        if (!orders.getPast().isEmpty()) {
            items.add(Header.PAST);
            items.addAll(orders.getPast());
        }
        submitList(items);
    }

    @Override
    public int getItemViewType(int position) {
        Object item = getItem(position);
        if (item instanceof Order) {
            return TYPE_ROW;
        }
        return item instanceof Header ? TYPE_HEADER : TYPE_EMPTY;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TYPE_HEADER:
                return new HeaderHolder(ItemBuyerOrdersHeaderBinding.inflate(inflater, parent, false));
            case TYPE_ROW:
                return new RowHolder(ItemBuyerOrderBinding.inflate(inflater, parent, false));
            case TYPE_EMPTY:
            default:
                return new EmptyHolder(ItemBuyerOrdersEmptyBinding.inflate(inflater, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).bind((Header) item);
        } else if (holder instanceof RowHolder) {
            ((RowHolder) holder).bind((Order) item);
        }
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        private final ItemBuyerOrdersHeaderBinding binding;

        HeaderHolder(ItemBuyerOrdersHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Header header) {
            binding.buyerOrdersHeaderText.setText(header.title);
        }
    }

    private static final class EmptyHolder extends RecyclerView.ViewHolder {
        EmptyHolder(ItemBuyerOrdersEmptyBinding binding) {
            super(binding.getRoot());
        }
    }

    private final class RowHolder extends RecyclerView.ViewHolder {
        private final ItemBuyerOrderBinding binding;

        RowHolder(ItemBuyerOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Order order) {
            binding.buyerOrderNumber.setText(order.getNumber().getValue());
            binding.buyerOrderDate.setText(BuyerOrderLabels.date(order.getCreatedAt()));
            binding.buyerOrderTotal.setText(PesoFormatter.format(order.getTotalCentavos()));
            binding.buyerOrderItems.setText(SaleItemSummary.of(order.getLines()));
            binding.buyerOrderStatus.setText(BuyerOrderLabels.statusLabel(order));
            binding.buyerOrderStatus.setTone(BuyerOrderLabels.tone(order.getStatus()));
            binding.buyerOrderRefunded.setVisibility(order.isRefundedDemo() ? View.VISIBLE : View.GONE);
            binding.buyerOrderCard.setOnClickListener(v -> orderListener.onOrderClick(order));
            binding.buyerOrderReorder.setOnClickListener(v -> reorderListener.onReorderClick(order));
            binding.buyerOrderReorder.setContentDescription(binding.getRoot().getContext().getString(
                    R.string.buyer_orders_reorder_description, order.getNumber().getValue()));
        }
    }
}
