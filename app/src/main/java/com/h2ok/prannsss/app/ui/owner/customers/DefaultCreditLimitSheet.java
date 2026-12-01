package com.h2ok.prannsss.app.ui.owner.customers;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetDefaultCreditLimitBinding;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;

/**
 * Bottom sheet for Settings, Credit: the utang limit new customers start with. Its view model
 * belongs to the Settings screen that shows the sheet.
 */
public class DefaultCreditLimitSheet extends BaseCustomerSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "DefaultCreditLimitSheet";

    private SheetDefaultCreditLimitBinding binding;
    private DefaultCreditLimitViewModel viewModel;
    @Nullable
    private DirtyTracker tracker;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetDefaultCreditLimitBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(DefaultCreditLimitViewModel.class);
        boolean restored = savedInstanceState != null;
        Long current = viewModel.getLimitCentavos().getValue();
        if (current != null && !restored) {
            binding.defaultLimitAmount.setCentavos(current);
        }
        tracker = DirtyTracker.startingWith(String.valueOf(restored ? binding.defaultLimitAmount
                .getCentavosOrNull() : current));
        binding.defaultLimitAmount.setOnAmountChangedListener(amount -> {
            binding.defaultLimitAmount.setErrorText(null);
            refreshGuard();
        });
        guardUnsavedChanges(() -> tracker != null && tracker.isDirty(
                String.valueOf(binding.defaultLimitAmount.getCentavosOrNull())));
        binding.defaultLimitCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.defaultLimitSave.setOnClickListener(v -> {
            if (!viewModel.save(binding.defaultLimitAmount.getCentavosOrNull())) {
                binding.defaultLimitAmount.setErrorText(getString(R.string.customers_form_limit_required));
            }
        });
        observeViewModel();
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.defaultLimitSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.defaultLimitSave.setEnabled(!saving);
        });
        viewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                binding.defaultLimitError.setText(CustomerTexts.message(message));
                binding.defaultLimitError.setVisibility(View.VISIBLE);
            }
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                View parent = requireParentFragment().getView();
                if (parent != null) {
                    Snackbar.make(parent, CustomerTexts.message(message), Snackbar.LENGTH_SHORT).show();
                }
                dismiss();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        tracker = null;
        super.onDestroyView();
    }
}
