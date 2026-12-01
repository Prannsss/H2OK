package com.h2ok.prannsss.app.ui.owner.customers;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetCustomerLendBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

/**
 * Bottom sheet to lend station gallons: how many, and the deposit that is collected for them. It
 * asks "Are you sure?" before saving.
 */
public class CustomerLendSheet extends BaseCustomerSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CustomerLendSheet";

    private static final int DEFAULT_QTY = 1;

    private SheetCustomerLendBinding binding;
    private CustomerProfileViewModel viewModel;
    private long depositPerGallon = -1L;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCustomerLendBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(CustomerProfileViewModel.class);
        UiState<CustomerProfileContent> state = viewModel.getContent().getValue();
        CustomerProfileContent content = state == null ? null : state.getData();
        depositPerGallon = content == null ? -1L : content.getDepositPerGallonCentavos();
        binding.customerLendHint.setText(depositPerGallon < 0L
                ? getString(R.string.customers_error_station)
                : getString(R.string.customers_lend_hint, PesoFormatter.format(depositPerGallon)));
        binding.customerLendStepper.setOnValueChangeListener((view2, value) -> {
            refresh();
            refreshGuard();
        });
        DirtyTracker tracker = DirtyTracker.startingWith(String.valueOf(DEFAULT_QTY));
        guardUnsavedChanges(() -> tracker.isDirty(String.valueOf(binding.customerLendStepper.getValue())));
        binding.customerLendCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.customerLendSave.setOnClickListener(v -> onSaveClicked());
        refresh();
        observeViewModel();
    }

    private void refresh() {
        int qty = binding.customerLendStepper.getValue();
        binding.customerLendError.setVisibility(View.GONE);
        if (depositPerGallon < 0L) {
            binding.customerLendDeposit.setText("");
            binding.customerLendBreakdown.setText("");
            return;
        }
        binding.customerLendDeposit.setText(PesoFormatter.format(depositPerGallon * qty));
        binding.customerLendBreakdown.setText(getString(R.string.customers_lend_breakdown, qty,
                PesoFormatter.format(depositPerGallon)));
    }

    private void onSaveClicked() {
        int qty = binding.customerLendStepper.getValue();
        CustomerMessage problem = viewModel.checkLend(qty);
        if (problem != null) {
            binding.customerLendError.setText(CustomerTexts.message(problem));
            binding.customerLendError.setVisibility(View.VISIBLE);
            return;
        }
        Customer customer = viewModel.currentCustomer();
        if (customer == null) {
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.customers_confirm_action_lend, CustomerTexts.gallons(requireContext(), qty),
                        customer.getName())
                .message(R.string.customers_confirm_lend_message,
                        PesoFormatter.format(depositPerGallon * qty), customer.getName(),
                        CustomerTexts.gallons(requireContext(), customer.getGallonsHeld() + qty))
                .confirmLabel(R.string.customers_action_lend)
                .onConfirm(() -> viewModel.lend(qty))
                .show();
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.customerLendSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.customerLendSave.setEnabled(!saving);
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getFormFailures().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                binding.customerLendError.setText(CustomerTexts.message(message));
                binding.customerLendError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
