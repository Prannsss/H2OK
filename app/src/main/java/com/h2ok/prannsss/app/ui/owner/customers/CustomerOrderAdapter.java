package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemCustomerOrderBinding;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.buyer.orders.BuyerOrderLabels;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderTexts;

/** Shows a customer's recent orders, walk-in and app, as tappable cards. */
public class CustomerOrderAdapter extends ListAdapter<Order, CustomerOrderAdapter.OrderViewHolder> {

    /** Receives taps on an order card. */
    @FunctionalInterface
    public interface OnOrderClickListener {
        /**
         * Called when a card is tapped.
         *
         * @param order the order on the card
         */
        void onOrderClick(@NonNull Order order);
    }

    private static final DiffUtil.ItemCallback<Order> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Order oldItem, @NonNull Order newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Order oldItem, @NonNull Order newItem) {
            return oldItem.equals(newItem);
        }
    };

    @Nullable
    private final OnOrderClickListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener receives card taps, may be null
     */
    public CustomerOrderAdapter(@Nullable OnOrderClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new OrderViewHolder(ItemCustomerOrderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** Holds the views of one order card. */
    static final class OrderViewHolder extends RecyclerView.ViewHolder {

        private final ItemCustomerOrderBinding binding;
        @Nullable
        private final OnOrderClickListener listener;

        OrderViewHolder(@NonNull ItemCustomerOrderBinding binding, @Nullable OnOrderClickListener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(@NonNull Order order) {
            Context context = itemView.getContext();
            String channel = context.getString(order.getChannel() == Channel.WALK_IN
                    ? R.string.customers_order_walk_in : R.string.customers_order_app);
            String status = context.getString(OwnerOrderTexts.statusLabel(order.getStatus()));
            String total = PesoFormatter.format(order.getTotalCentavos());
            binding.customerOrderNumber.setText(order.getNumber().getValue());
            binding.customerOrderMeta.setText(context.getString(R.string.customers_order_meta,
                    BuyerOrderLabels.date(order.getCreatedAt()), channel));
            binding.customerOrderTotal.setText(total);
            binding.customerOrderStatus.setText(status);
            binding.customerOrderStatus.setTone(BuyerOrderLabels.tone(order.getStatus()));
            binding.customerOrderCard.setContentDescription(context.getString(
                    R.string.customers_order_description, order.getNumber().getValue(), channel,
                    total, status));
            binding.customerOrderCard.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onOrderClick(order);
                }
            });
        }
    }
}
