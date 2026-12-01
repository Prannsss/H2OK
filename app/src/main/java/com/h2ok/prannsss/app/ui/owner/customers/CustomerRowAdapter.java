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
import com.h2ok.prannsss.app.databinding.ItemOwnerCustomerBinding;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.ArrayList;
import java.util.List;

/** Shows customers as cards with utang, gallons held, the App tag and the "Same person?" dot. */
public class CustomerRowAdapter extends ListAdapter<CustomerRow, CustomerRowAdapter.RowViewHolder> {

    /** Receives taps on a customer card. */
    @FunctionalInterface
    public interface OnCustomerClickListener {
        /**
         * Called when a card is tapped.
         *
         * @param row the row that was tapped
         */
        void onCustomerClick(@NonNull CustomerRow row);
    }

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

    @Nullable
    private final OnCustomerClickListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener receives card taps, may be null
     */
    public CustomerRowAdapter(@Nullable OnCustomerClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public RowViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RowViewHolder(ItemOwnerCustomerBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull RowViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** Holds the views of one customer card. */
    static final class RowViewHolder extends RecyclerView.ViewHolder {

        private final ItemOwnerCustomerBinding binding;
        @Nullable
        private final OnCustomerClickListener listener;

        RowViewHolder(@NonNull ItemOwnerCustomerBinding binding,
                @Nullable OnCustomerClickListener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(@NonNull CustomerRow row) {
            Context context = itemView.getContext();
            Customer customer = row.getCustomer();
            CreditStatus status = row.getStatus();
            List<String> spoken = new ArrayList<>();
            spoken.add(customer.getName());
            binding.ownerCustomerName.setText(customer.getName());
            binding.ownerCustomerAppTag.setVisibility(customer.isAppBuyer() ? View.VISIBLE : View.GONE);
            binding.ownerCustomerMobile.setText(CustomerTexts.mobile(context, customer));

            boolean showUtang = customer.getBalanceCentavos() > 0L || status == CreditStatus.CLOSED;
            binding.ownerCustomerUtangRow.setVisibility(showUtang ? View.VISIBLE : View.GONE);
            if (showUtang) {
                String owed = PesoFormatter.format(customer.getBalanceCentavos());
                binding.ownerCustomerUtang.setText(context.getString(R.string.customers_row_utang, owed));
                spoken.add(context.getString(R.string.customers_row_utang, owed));
                int label = CustomerTexts.statusLabel(status);
                binding.ownerCustomerChip.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
                if (label != 0) {
                    binding.ownerCustomerChip.setText(label);
                    binding.ownerCustomerChip.setTone(CustomerTexts.statusTone(status));
                    spoken.add(context.getString(label));
                }
            }
            boolean holds = customer.getGallonsHeld() > 0;
            binding.ownerCustomerGallons.setVisibility(holds ? View.VISIBLE : View.GONE);
            if (holds) {
                String held = context.getString(R.string.customers_row_gallons,
                        CustomerTexts.gallons(context, customer.getGallonsHeld()));
                binding.ownerCustomerGallons.setText(held);
                spoken.add(held);
            }
            binding.ownerCustomerSamePerson.setVisibility(
                    row.isSamePersonCandidate() ? View.VISIBLE : View.GONE);
            if (row.isSamePersonCandidate()) {
                spoken.add(context.getString(R.string.customers_same_person));
            }
            binding.ownerCustomerCard.setContentDescription(context.getString(
                    R.string.customers_row_description, String.join(", ", spoken)));
            binding.ownerCustomerCard.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCustomerClick(row);
                }
            });
        }
    }
}
