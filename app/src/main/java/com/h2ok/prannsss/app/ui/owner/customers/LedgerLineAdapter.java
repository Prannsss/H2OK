package com.h2ok.prannsss.app.ui.owner.customers;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemLedgerEntryBinding;

/** Shows history lines: what happened, when, and the signed amount. */
public class LedgerLineAdapter
        extends ListAdapter<CustomerTexts.LedgerLine, LedgerLineAdapter.LineViewHolder> {

    private static final DiffUtil.ItemCallback<CustomerTexts.LedgerLine> DIFF =
            new DiffUtil.ItemCallback<>() {
                @Override
                public boolean areItemsTheSame(@NonNull CustomerTexts.LedgerLine oldItem,
                        @NonNull CustomerTexts.LedgerLine newItem) {
                    return oldItem.getTitle().equals(newItem.getTitle())
                            && oldItem.getDetail().equals(newItem.getDetail());
                }

                @Override
                public boolean areContentsTheSame(@NonNull CustomerTexts.LedgerLine oldItem,
                        @NonNull CustomerTexts.LedgerLine newItem) {
                    return oldItem.equals(newItem);
                }
            };

    /** Creates the adapter. */
    public LedgerLineAdapter() {
        super(DIFF);
    }

    @NonNull
    @Override
    public LineViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new LineViewHolder(ItemLedgerEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull LineViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** Holds the views of one history line. */
    static final class LineViewHolder extends RecyclerView.ViewHolder {

        private final ItemLedgerEntryBinding binding;

        LineViewHolder(@NonNull ItemLedgerEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull CustomerTexts.LedgerLine line) {
            binding.ledgerEntryTitle.setText(line.getTitle());
            binding.ledgerEntryDetail.setText(line.getDetail());
            binding.ledgerEntryAmount.setText(line.getAmount());
            binding.ledgerEntryAmount.setTextColor(MaterialColors.getColor(itemView,
                    line.getTone() == CustomerTexts.LedgerLine.Tone.GOOD
                            ? R.attr.colorSuccess : com.google.android.material.R.attr.colorOnSurface));
            binding.ledgerEntryCard.setContentDescription(binding.getRoot().getContext().getString(
                    R.string.customer_ledger_entry_description, line.getTitle(), line.getAmount(),
                    line.getDetail()));
        }
    }
}
