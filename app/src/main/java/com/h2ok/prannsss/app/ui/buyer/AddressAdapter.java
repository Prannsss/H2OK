package com.h2ok.prannsss.app.ui.buyer;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemBuyerAddressBinding;
import com.h2ok.prannsss.app.domain.model.Address;

import java.util.Objects;

/** Shows saved addresses as cards with edit, delete and set-as-default actions. */
public class AddressAdapter extends ListAdapter<Address, AddressAdapter.AddressViewHolder> {

    /** What the person asked to do with an address card. */
    public enum AddressAction {
        /** Open the edit sheet. */
        EDIT,
        /** Ask to delete the address. */
        DELETE,
        /** Make the address the default. */
        SET_DEFAULT
    }

    /** Receives card actions. */
    @FunctionalInterface
    public interface OnAddressActionListener {
        /**
         * Called when a card button is tapped.
         *
         * @param address the address on the card
         * @param action what was asked
         */
        void onAddressAction(@NonNull Address address, @NonNull AddressAction action);
    }

    private static final DiffUtil.ItemCallback<Address> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Address oldItem, @NonNull Address newItem) {
            return Objects.equals(oldItem.getId(), newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Address oldItem, @NonNull Address newItem) {
            return oldItem.equals(newItem);
        }
    };

    @Nullable
    private final OnAddressActionListener listener;

    /**
     * Creates the adapter.
     *
     * @param listener receives card actions, may be null
     */
    public AddressAdapter(@Nullable OnAddressActionListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public AddressViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new AddressViewHolder(ItemBuyerAddressBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull AddressViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    /** Holds one address card. */
    static final class AddressViewHolder extends RecyclerView.ViewHolder {

        private final ItemBuyerAddressBinding binding;

        AddressViewHolder(@NonNull ItemBuyerAddressBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Address address, @Nullable OnAddressActionListener listener) {
            binding.addressLine.setText(address.getLine());
            binding.addressArea.setText(binding.getRoot().getContext().getString(
                    R.string.buyer_address_barangay_city, address.getBarangay(), address.getCity()));
            boolean hasLandmark = !address.getLandmark().isEmpty();
            binding.addressLandmark.setVisibility(hasLandmark ? View.VISIBLE : View.GONE);
            if (hasLandmark) {
                binding.addressLandmark.setText(binding.getRoot().getContext().getString(
                        R.string.buyer_address_landmark, address.getLandmark()));
            }
            boolean isDefault = address.isDefault();
            binding.addressDefaultChip.setVisibility(isDefault ? View.VISIBLE : View.GONE);
            binding.addressSetDefault.setVisibility(isDefault ? View.GONE : View.VISIBLE);
            binding.addressActionSpacer.setVisibility(isDefault ? View.VISIBLE : View.GONE);
            binding.addressEdit.setContentDescription(binding.getRoot().getContext().getString(
                    R.string.buyer_address_edit_description, address.getLine()));
            binding.addressDelete.setContentDescription(binding.getRoot().getContext().getString(
                    R.string.buyer_address_delete_description, address.getLine()));
            binding.addressEdit.setOnClickListener(v -> dispatch(listener, address, AddressAction.EDIT));
            binding.addressDelete.setOnClickListener(
                    v -> dispatch(listener, address, AddressAction.DELETE));
            binding.addressSetDefault.setOnClickListener(
                    v -> dispatch(listener, address, AddressAction.SET_DEFAULT));
        }

        private static void dispatch(@Nullable OnAddressActionListener listener,
                @NonNull Address address, @NonNull AddressAction action) {
            if (listener != null) {
                listener.onAddressAction(address, action);
            }
        }
    }
}
