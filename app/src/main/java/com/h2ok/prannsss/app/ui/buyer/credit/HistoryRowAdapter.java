package com.h2ok.prannsss.app.ui.buyer.credit;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemBuyerCreditRowBinding;
import com.h2ok.prannsss.app.ui.owner.counter.CounterTexts;
import com.h2ok.prannsss.app.ui.owner.sales.SalesFormats;

/** Shows history rows as cards: what happened, when, and the amount. */
public final class HistoryRowAdapter extends ListAdapter<HistoryRow, HistoryRowAdapter.Holder> {

    private static final DiffUtil.ItemCallback<HistoryRow> DIFF = new DiffUtil.ItemCallback<HistoryRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull HistoryRow oldItem, @NonNull HistoryRow newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull HistoryRow oldItem, @NonNull HistoryRow newItem) {
            return oldItem.equals(newItem);
        }
    };

    /** Creates an empty adapter. */
    public HistoryRowAdapter() {
        super(DIFF);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemBuyerCreditRowBinding.inflate(LayoutInflater.from(parent.getContext()),
                parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position));
    }

    /** Holds one row view. */
    static final class Holder extends RecyclerView.ViewHolder {
        private final ItemBuyerCreditRowBinding binding;

        Holder(ItemBuyerCreditRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(HistoryRow row) {
            Context context = itemView.getContext();
            binding.creditRowTitle.setText(title(context, row));
            binding.creditRowDetail.setText(SalesFormats.dateTime(row.getAt(), SalesFormats.ZONE));
            String note = row.getNote();
            binding.creditRowNote.setVisibility(note == null ? View.GONE : View.VISIBLE);
            binding.creditRowNote.setText(note == null ? "" : note);
            binding.creditRowValue.setText(value(context, row));
        }

        private static String title(Context context, HistoryRow row) {
            switch (row.getKind()) {
                case CHARGE:
                    return context.getString(R.string.buyer_credit_row_charge);
                case PAYMENT:
                    return row.getMethod() == null
                            ? context.getString(R.string.buyer_credit_row_payment)
                            : context.getString(R.string.buyer_credit_row_payment_method,
                                    context.getString(CounterTexts.methodLabel(row.getMethod())));
                case ADJUST:
                    return context.getString(R.string.buyer_credit_row_adjust);
                case BORROWED:
                    return context.getResources().getQuantityString(R.plurals.buyer_credit_row_lend,
                            row.getGallons(), row.getGallons());
                case RETURNED:
                    return context.getResources().getQuantityString(R.plurals.buyer_credit_row_return,
                            row.getGallons(), row.getGallons());
                default:
                    throw new IllegalStateException("Unknown kind " + row.getKind());
            }
        }

        private static String value(Context context, HistoryRow row) {
            long amount = row.getAmountCentavos();
            switch (row.getKind()) {
                case BORROWED:
                    return context.getString(R.string.buyer_credit_row_deposit_paid,
                            PesoFormatter.format(amount));
                case RETURNED:
                    return context.getString(R.string.buyer_credit_row_deposit_refunded,
                            PesoFormatter.format(amount));
                default:
                    return PesoFormatter.formatWithSign(amount);
            }
        }
    }
}
