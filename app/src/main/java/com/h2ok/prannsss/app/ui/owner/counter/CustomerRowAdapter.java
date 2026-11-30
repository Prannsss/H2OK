package com.h2ok.prannsss.app.ui.owner.counter;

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
import com.h2ok.prannsss.app.databinding.ItemCustomerRowBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.components.StatusChip;

import java.util.Objects;

/** The customers in the picker: name, mobile number and what they owe or that credit is off. */
public class CustomerRowAdapter extends ListAdapter<Customer, CustomerRowAdapter.RowHolder> {

    /** Called when a customer row is tapped. */
    @FunctionalInterface
    public interface OnCustomerClickListener {
        /**
         * Called when a row was tapped.
         *
         * @param customer the customer of the row
         */
        void onCustomerClick(@NonNull Customer customer);
    }

    private static final DiffUtil.ItemCallback<Customer> DIFF = new DiffUtil.ItemCallback<Customer>() {
        @Override
        public boolean areItemsTheSame(@NonNull Customer oldItem, @NonNull Customer newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Customer oldItem, @NonNull Customer newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final OnCustomerClickListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener called when a customer is tapped
     */
    public CustomerRowAdapter(@NonNull OnCustomerClickListener listener) {
        super(DIFF);
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    @NonNull
    @Override
    public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RowHolder(ItemCustomerRowBinding.inflate(LayoutInflater.from(parent.getContext()),
                parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RowHolder holder, int position) {
        Customer customer = getItem(position);
        Context context = holder.binding.getRoot().getContext();
        ItemCustomerRowBinding binding = holder.binding;
        binding.customerRowName.setText(customer.getName());
        boolean hasMobile = customer.getMobile() != null;
        binding.customerRowMobile.setText(hasMobile ? customer.getMobile().display() : "");
        binding.customerRowMobile.setVisibility(hasMobile ? View.VISIBLE : View.GONE);
        String status;
        if (!customer.isCreditEnabled()) {
            status = context.getString(R.string.counter_picker_credit_off);
            binding.customerRowChip.setTone(StatusChip.Tone.NEUTRAL);
        } else if (customer.getBalanceCentavos() > 0) {
            status = context.getString(R.string.counter_picker_owes,
                    PesoFormatter.format(customer.getBalanceCentavos()));
            binding.customerRowChip.setTone(StatusChip.Tone.WARNING);
        } else {
            status = null;
        }
        binding.customerRowChip.setVisibility(status == null ? View.GONE : View.VISIBLE);
        binding.customerRowChip.setText(status);
        binding.customerRowCard.setContentDescription(status == null ? customer.getName()
                : context.getString(R.string.counter_picker_row_description, customer.getName(), status));
        binding.customerRowCard.setOnClickListener(v -> listener.onCustomerClick(customer));
    }

    /** Holds one customer row. */
    static final class RowHolder extends RecyclerView.ViewHolder {
        private final ItemCustomerRowBinding binding;

        RowHolder(ItemCustomerRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
