package com.h2ok.prannsss.app.ui.owner.counter;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.databinding.SheetCustomerPickerBinding;
import com.h2ok.prannsss.app.domain.model.Customer;

import dagger.hilt.android.AndroidEntryPoint;

/** Bottom sheet to pick the customer for an utang sale, or add a new one on the spot. */
@AndroidEntryPoint
public class CustomerPickerSheet extends CounterSheet implements CustomerPickerScreen.Host {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CounterCustomerPickerSheet";

    /** Hears which customer was chosen. */
    @FunctionalInterface
    public interface Listener {
        /**
         * Called when the owner picked or created a customer; the picker closes afterwards.
         *
         * @param customer the customer
         */
        void onCustomerChosen(@NonNull Customer customer);
    }

    private SheetCustomerPickerBinding binding;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCustomerPickerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CustomerPickerViewModel viewModel = new ViewModelProvider(this).get(CustomerPickerViewModel.class);
        guardUnsavedChanges(() -> binding != null
                && binding.pickerFormSection.getVisibility() == View.VISIBLE
                && (!textOf(binding.newNameInput.getText()).isEmpty()
                        || !binding.newMobileLayout.getDigits().isEmpty()));
        binding.newNameInput.addTextChangedListener(new AfterTextChanged(text -> refreshGuard()));
        binding.newMobileLayout.getEditText().addTextChangedListener(
                new AfterTextChanged(text -> refreshGuard()));
        binding.newBack.setOnClickListener(v -> viewModel.setCreating(false));
        CustomerPickerScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    private static String textOf(@Nullable CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    @Override
    public void onCustomerChosen(@NonNull Customer customer) {
        Fragment parent = getParentFragment();
        if (parent instanceof Listener) {
            ((Listener) parent).onCustomerChosen(customer);
        }
        dismissAllowingStateLoss();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
