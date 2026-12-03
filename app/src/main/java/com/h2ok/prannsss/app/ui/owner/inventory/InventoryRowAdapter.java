package com.h2ok.prannsss.app.ui.owner.inventory;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemInventoryRowBinding;
import com.h2ok.prannsss.app.domain.StockLevel;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.ui.components.StatusChip;
import com.h2ok.prannsss.app.ui.motion.MeterAnimator;

/** Shows inventory items as cards with on-hand amount, an OK/Low chip and a level bar. */
public class InventoryRowAdapter
        extends ListAdapter<InventoryItem, InventoryRowAdapter.RowViewHolder> {

    /** Receives taps on an item card. */
    @FunctionalInterface
    public interface OnItemClickListener {
        /**
         * Called when a card is tapped.
         *
         * @param item the item on the card
         */
        void onItemClick(@NonNull InventoryItem item);
    }

    private static final DiffUtil.ItemCallback<InventoryItem> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull InventoryItem oldItem, @NonNull InventoryItem newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull InventoryItem oldItem,
                @NonNull InventoryItem newItem) {
            return oldItem.equals(newItem);
        }
    };

    @Nullable
    private final OnItemClickListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener receives card taps, may be null
     */
    public InventoryRowAdapter(@Nullable OnItemClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public RowViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RowViewHolder(ItemInventoryRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull RowViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    @Override
    public void onViewRecycled(@NonNull RowViewHolder holder) {
        holder.release();
        super.onViewRecycled(holder);
    }

    /** Holds the views of one item card. */
    static final class RowViewHolder extends RecyclerView.ViewHolder {

        private final ItemInventoryRowBinding binding;
        @Nullable
        private final OnItemClickListener listener;
        /** The item this row showed last, so a refresh of the same item does not grow the bar again. */
        @Nullable
        private String boundItemId;

        RowViewHolder(@NonNull ItemInventoryRowBinding binding,
                @Nullable OnItemClickListener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(@NonNull InventoryItem item) {
            Context context = itemView.getContext();
            boolean low = StockLevel.of(item) == StockLevel.LOW;
            String onHand = QuantityFormat.withUnit(item.getOnHand(), item.getUnit());
            String levelText = context.getString(
                    low ? R.string.inventory_level_low : R.string.inventory_level_ok);
            binding.inventoryRowName.setText(item.getName());
            binding.inventoryRowOnHand.setText(onHand);
            binding.inventoryRowChip.setText(levelText);
            binding.inventoryRowChip.setTone(low ? StatusChip.Tone.WARNING : StatusChip.Tone.SUCCESS);
            binding.inventoryRowBar.setIndicatorColor(MaterialColors.getColor(itemView,
                    low ? R.attr.colorWarning : androidx.appcompat.R.attr.colorPrimary));
            bindLevelBar(item);
            binding.inventoryRowReorder.setText(context.getString(R.string.inventory_row_reorder,
                    QuantityFormat.withUnit(item.getReorderLevel(), item.getUnit())));
            binding.inventoryRowCard.setContentDescription(context.getString(
                    R.string.inventory_row_description, item.getName(), onHand, levelText));
            binding.inventoryRowCard.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onItemClick(item);
                }
            });
        }

        private void bindLevelBar(@NonNull InventoryItem item) {
            int percent = StockLevel.fillPercent(item);
            if (item.getId().equals(boundItemId)) {
                MeterAnimator.setInstant(binding.inventoryRowBar, percent);
            } else {
                MeterAnimator.animateFromZero(binding.inventoryRowBar, percent);
            }
            boundItemId = item.getId();
        }

        /** Stops any fill in progress when the row goes back to the pool. */
        void release() {
            boundItemId = null;
            MeterAnimator.setInstant(binding.inventoryRowBar, 0);
        }
    }
}
