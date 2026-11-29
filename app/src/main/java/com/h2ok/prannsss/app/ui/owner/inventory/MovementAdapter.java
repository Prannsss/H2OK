package com.h2ok.prannsss.app.ui.owner.inventory;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemInventoryMovementBinding;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Shows an item's stock movements as cards: type, signed amount, reason, note, cost and time. */
public class MovementAdapter extends ListAdapter<StockMovement, MovementAdapter.MovementViewHolder> {

    private static final String DATE_PATTERN = "MMM d, h:mm a";
    private static final DiffUtil.ItemCallback<StockMovement> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull StockMovement oldItem,
                @NonNull StockMovement newItem) {
            return Objects.equals(oldItem.getId(), newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull StockMovement oldItem,
                @NonNull StockMovement newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final DateTimeFormatter dateFormat;

    /**
     * Creates the adapter.
     *
     * @param zone the zone movement times are shown in, required
     */
    public MovementAdapter(@NonNull ZoneId zone) {
        super(DIFF);
        this.dateFormat = DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.US)
                .withZone(Objects.requireNonNull(zone, "zone"));
    }

    @NonNull
    @Override
    public MovementViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new MovementViewHolder(ItemInventoryMovementBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false), dateFormat);
    }

    @Override
    public void onBindViewHolder(@NonNull MovementViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** Holds the views of one movement card. */
    static final class MovementViewHolder extends RecyclerView.ViewHolder {

        private final ItemInventoryMovementBinding binding;
        private final DateTimeFormatter dateFormat;

        MovementViewHolder(@NonNull ItemInventoryMovementBinding binding,
                @NonNull DateTimeFormatter dateFormat) {
            super(binding.getRoot());
            this.binding = binding;
            this.dateFormat = dateFormat;
        }

        void bind(@NonNull StockMovement movement) {
            Context context = itemView.getContext();
            String typeLabel = context.getString(InventoryTexts.movementType(movement.getType()));
            String title = typeLabel;
            if (movement.getReason() != null) {
                title = context.getString(R.string.inventory_movement_title_reason, typeLabel,
                        context.getString(InventoryTexts.reason(movement.getReason())));
            }
            String amount = QuantityFormat.signed(movement.getQty());
            binding.inventoryMovementIcon.setImageResource(iconFor(movement.getType()));
            binding.inventoryMovementTitle.setText(title);
            binding.inventoryMovementAmount.setText(amount);
            binding.inventoryMovementAmount.setTextColor(MaterialColors.getColor(itemView,
                    movement.getQty().isNegative()
                            ? androidx.appcompat.R.attr.colorError : R.attr.colorSuccess));
            bindOptional(binding.inventoryMovementNote, movement.getNote());
            Long cost = movement.getCostCentavos();
            bindOptional(binding.inventoryMovementCost, cost == null ? ""
                    : context.getString(R.string.inventory_movement_cost,
                            PesoFormatter.format(cost)));
            String date = dateFormat.format(movement.getAt());
            binding.inventoryMovementDate.setText(date);
            binding.inventoryMovementCard.setContentDescription(
                    context.getString(R.string.inventory_movement_description, title, amount, date));
        }

        private static void bindOptional(android.widget.TextView view, String text) {
            view.setText(text);
            view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        }

        @DrawableRes
        private static int iconFor(StockMovementType type) {
            switch (type) {
                case IN:
                    return R.drawable.ic_add;
                case ADJUST:
                    return R.drawable.ic_edit;
                case SALE:
                    return R.drawable.ic_receipt;
                case VOID_REVERSAL:
                default:
                    return R.drawable.ic_refresh;
            }
        }
    }
}
