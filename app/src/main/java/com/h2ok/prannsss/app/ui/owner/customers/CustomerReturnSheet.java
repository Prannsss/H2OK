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
import com.h2ok.prannsss.app.databinding.SheetCustomerReturnBinding;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

/**
 * Bottom sheet to take gallons back: how many (at most what the customer holds) and how the
 * deposit is refunded, in cash or off the utang. It asks "Are you sure?" before saving.
 */
public class CustomerReturnSheet extends BaseCustomerSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CustomerReturnSheet";

    private SheetCustomerReturnBinding binding;
    private CustomerProfileViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCustomerReturnBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(CustomerProfileViewModel.class);
        Customer customer = viewModel.currentCustomer();
        int held = customer == null ? 1 : Math.max(1, customer.getGallonsHeld());
        binding.customerReturnStepper.setMaxValue(held);
        binding.customerReturnStepper.setValue(1);
        binding.customerReturnHint.setText(getString(R.string.customers_return_hint,
                CustomerTexts.gallons(requireContext(), customer == null ? 0 : customer.getGallonsHeld())));
        binding.customerReturnStepper.setOnValueChangeListener((view2, value) -> {
            refresh();
            refreshGuard();
        });
        binding.customerReturnModes.addOnButtonCheckedListener((group, id, checked) -> {
            refresh();
            refreshGuard();
        });
        DirtyTracker tracker = DirtyTracker.startingWith("1", RefundMode.CASH_BACK.name());
        guardUnsavedChanges(() -> tracker.isDirty(
                String.valueOf(binding.customerReturnStepper.getValue()), mode().name()));
        binding.customerReturnCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.customerReturnSave.setOnClickListener(v -> onSaveClicked());
        refresh();
        observeViewModel();
    }

    @NonNull
    private RefundMode mode() {
        return binding.customerReturnModes.getCheckedButtonId() == R.id.customerReturnOff
                ? RefundMode.OFF_UTANG : RefundMode.CASH_BACK;
    }

    private void refresh() {
        binding.customerReturnError.setVisibility(View.GONE);
        CustomerChange change = viewModel.previewReturn(binding.customerReturnStepper.getValue(), mode());
        if (change == null) {
            binding.customerReturnRefund.setText("");
            binding.customerReturnBreakdown.setText("");
            return;
        }
        long refund = -change.getDepositDeltaCentavos();
        long offUtang = -change.getBalanceDeltaCentavos();
        binding.customerReturnRefund.setText(PesoFormatter.format(refund));
        binding.customerReturnBreakdown.setText(getString(R.string.customers_return_breakdown,
                PesoFormatter.format(offUtang), PesoFormatter.format(change.getCashBackCentavos())));
    }

    private void onSaveClicked() {
        int qty = binding.customerReturnStepper.getValue();
        RefundMode mode = mode();
        CustomerMessage problem = viewModel.checkReturn(qty, mode);
        CustomerChange change = viewModel.previewReturn(qty, mode);
        Customer customer = viewModel.currentCustomer();
        if (problem != null || change == null || customer == null) {
            binding.customerReturnError.setText(CustomerTexts.message(
                    problem == null ? CustomerMessage.CUSTOMER_REQUIRED : problem));
            binding.customerReturnError.setVisibility(View.VISIBLE);
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.customers_confirm_action_return,
                        CustomerTexts.gallons(requireContext(), qty), customer.getName())
                .message(R.string.customers_confirm_return_message,
                        PesoFormatter.format(-change.getDepositDeltaCentavos()),
                        PesoFormatter.format(-change.getBalanceDeltaCentavos()),
                        PesoFormatter.format(change.getCashBackCentavos()))
                .confirmLabel(R.string.customers_action_return)
                .onConfirm(() -> viewModel.returnGallons(qty, mode))
                .show();
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.customerReturnSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.customerReturnSave.setEnabled(!saving);
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getFormFailures().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                binding.customerReturnError.setText(CustomerTexts.message(message));
                binding.customerReturnError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
