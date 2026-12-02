package com.h2ok.prannsss.app.ui.owner.expenses;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ItemExpenseHeaderBinding;
import com.h2ok.prannsss.app.databinding.ItemExpenseLineBinding;
import com.h2ok.prannsss.app.domain.report.ExpenseSummary;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Shows the expense list: a date heading with the day's total, then a card for each expense. */
public class ExpenseRowAdapter extends ListAdapter<ExpenseListItem, RecyclerView.ViewHolder> {

    /** Receives taps on an expense card. */
    @FunctionalInterface
    public interface OnLineClickListener {
        /**
         * Called when a card is tapped.
         *
         * @param line the expense line on the card
         */
        void onLineClick(@NonNull ExpenseSummary.Line line);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_LINE = 1;
    private static final String DATE_PATTERN = "EEEE, MMM d";

    private static final DiffUtil.ItemCallback<ExpenseListItem> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull ExpenseListItem oldItem, @NonNull ExpenseListItem newItem) {
            if (oldItem.isHeader() != newItem.isHeader()) {
                return false;
            }
            if (oldItem.isHeader()) {
                return oldItem.getDate().equals(newItem.getDate());
            }
            return oldItem.getLine().getSourceId().equals(newItem.getLine().getSourceId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ExpenseListItem oldItem, @NonNull ExpenseListItem newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.US);
    @Nullable
    private final OnLineClickListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener receives card taps, may be null
     */
    public ExpenseRowAdapter(@Nullable OnLineClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).isHeader() ? TYPE_HEADER : TYPE_LINE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemExpenseHeaderBinding.inflate(inflater, parent, false));
        }
        return new LineHolder(ItemExpenseLineBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ExpenseListItem item = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).bind(item);
        } else {
            ((LineHolder) holder).bind(item.getLine());
        }
    }

    private final class HeaderHolder extends RecyclerView.ViewHolder {
        private final ItemExpenseHeaderBinding binding;

        HeaderHolder(ItemExpenseHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ExpenseListItem item) {
            binding.expenseHeaderDate.setText(dateFormat.format(item.getDate()));
            binding.expenseHeaderTotal.setText(PesoFormatter.format(item.getDayTotalCentavos()));
        }
    }

    private final class LineHolder extends RecyclerView.ViewHolder {
        private final ItemExpenseLineBinding binding;

        LineHolder(ItemExpenseLineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ExpenseSummary.Line line) {
            Context context = binding.getRoot().getContext();
            String category = context.getString(ExpenseTexts.category(line.getCategory()));
            String amount = PesoFormatter.format(line.getAmountCentavos());
            binding.expenseLineIcon.setImageResource(ExpenseTexts.icon(line.getCategory()));
            binding.expenseLineCategory.setText(category);
            binding.expenseLineAmount.setText(amount);
            String note = line.getNote();
            binding.expenseLineNote.setText(note);
            binding.expenseLineNote.setVisibility(note == null || note.isEmpty() ? View.GONE : View.VISIBLE);
            binding.expenseLineTag.setVisibility(line.isAutomatic() ? View.VISIBLE : View.GONE);
            binding.expenseLineCard.setContentDescription(note == null || note.isEmpty()
                    ? context.getString(R.string.expenses_line_description, category, amount)
                    : context.getString(R.string.expenses_line_description_note, category, amount, note));
            binding.expenseLineCard.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onLineClick(line);
                }
            });
        }
    }
}
