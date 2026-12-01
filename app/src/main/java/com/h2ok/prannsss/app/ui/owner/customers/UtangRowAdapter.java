package com.h2ok.prannsss.app.ui.owner.customers;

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
import com.h2ok.prannsss.app.databinding.ItemUtangRowBinding;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

/** Shows the customers who owe utang: balance, owing since, a limit bar and the Near or Limit chip. */
public class UtangRowAdapter extends ListAdapter<CustomerRow, UtangRowAdapter.RowViewHolder> {

    private static final DiffUtil.ItemCallback<CustomerRow> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull CustomerRow oldItem, @NonNull CustomerRow newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull CustomerRow oldItem, @NonNull CustomerRow newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final CustomerRowAdapter.OnCustomerClickListener listener;
    private final Supplier<Instant> now;

    /**
     * Creates the adapter.
     *
     * @param listener receives card taps, required
     * @param now tells the current moment, to show how long each customer has owed
     */
    public UtangRowAdapter(@NonNull CustomerRowAdapter.OnCustomerClickListener listener,
            @NonNull Supplier<Instant> now) {
        super(DIFF);
        this.listener = Objects.requireNonNull(listener, "listener");
        this.now = Objects.requireNonNull(now, "now");
    }

    @NonNull
    @Override
    public RowViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RowViewHolder(ItemUtangRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull RowViewHolder holder, int position) {
        holder.bind(getItem(position), now.get());
    }

    /** Holds the views of one utang card. */
    static final class RowViewHolder extends RecyclerView.ViewHolder {

        private final ItemUtangRowBinding binding;
        private final CustomerRowAdapter.OnCustomerClickListener listener;

        RowViewHolder(@NonNull ItemUtangRowBinding binding,
                @NonNull CustomerRowAdapter.OnCustomerClickListener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(@NonNull CustomerRow row, @Nullable Instant now) {
            Context context = itemView.getContext();
            Customer customer = row.getCustomer();
            CreditStatus status = row.getStatus();
            String balance = PesoFormatter.format(customer.getBalanceCentavos());
            binding.utangRowName.setText(customer.getName());
            binding.utangRowBalance.setText(balance);
            int label = CustomerTexts.statusLabel(status);
            binding.utangRowChip.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
            if (label != 0) {
                binding.utangRowChip.setText(label);
                binding.utangRowChip.setTone(CustomerTexts.statusTone(status));
            }
            boolean hasSince = customer.getOwingSince() != null && now != null;
            binding.utangRowSince.setVisibility(hasSince ? View.VISIBLE : View.GONE);
            if (hasSince) {
                binding.utangRowSince.setText(CustomerTexts.owingSince(context,
                        customer.getOwingSince(), now));
            }
            binding.utangRowMeter.setVisibility(customer.isCreditEnabled() ? View.VISIBLE : View.GONE);
            if (customer.isCreditEnabled()) {
                binding.utangRowMeter.setCustomer(customer);
            }
            binding.utangRowCard.setContentDescription(context.getString(R.string.utang_row_description,
                    customer.getName(), balance, label == 0 ? "" : context.getString(label)));
            binding.utangRowCard.setOnClickListener(v -> listener.onCustomerClick(row));
        }
    }
}
