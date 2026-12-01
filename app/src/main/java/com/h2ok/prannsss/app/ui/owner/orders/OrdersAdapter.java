package com.h2ok.prannsss.app.ui.owner.orders;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.databinding.ItemOwnerOrderBinding;

import java.util.Objects;

/** Lists the order cards of the owner's Orders tab. */
public final class OrdersAdapter extends ListAdapter<OrderCardModel, OrdersAdapter.Holder> {

    private static final DiffUtil.ItemCallback<OrderCardModel> DIFF =
            new DiffUtil.ItemCallback<OrderCardModel>() {
                @Override
                public boolean areItemsTheSame(@NonNull OrderCardModel a, @NonNull OrderCardModel b) {
                    return a.getOrder().getId().equals(b.getOrder().getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull OrderCardModel a, @NonNull OrderCardModel b) {
                    return a.equals(b);
                }
            };

    private final OrderCardView.OnOpenListener openListener;
    private final OrderCardView.OnActionListener actionListener;

    /**
     * Creates the adapter.
     *
     * @param openListener hears a tap on a card
     * @param actionListener hears a tap on a card's primary button
     */
    public OrdersAdapter(@NonNull OrderCardView.OnOpenListener openListener,
            @NonNull OrderCardView.OnActionListener actionListener) {
        super(DIFF);
        this.openListener = Objects.requireNonNull(openListener, "openListener");
        this.actionListener = Objects.requireNonNull(actionListener, "actionListener");
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOwnerOrderBinding binding = ItemOwnerOrderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        binding.ownerOrderCard.setOnOpenListener(openListener);
        binding.ownerOrderCard.setOnActionListener(actionListener);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.binding.ownerOrderCard.bind(getItem(position));
    }

    /** Holds one card. */
    static final class Holder extends RecyclerView.ViewHolder {
        private final ItemOwnerOrderBinding binding;

        Holder(ItemOwnerOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
