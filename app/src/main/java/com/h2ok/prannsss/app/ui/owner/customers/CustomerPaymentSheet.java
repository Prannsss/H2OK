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
import com.h2ok.prannsss.app.databinding.SheetCustomerPaymentBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.motion.Haptics;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderTexts;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Bottom sheet to record a payment of utang: an amount of at most what is owed, a "Pay full" chip
 * and the way it is paid (cash, or the GCash and Maya demos). It asks "Are you sure?" before saving.
 */
@AndroidEntryPoint
public class CustomerPaymentSheet extends BaseCustomerSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CustomerPaymentSheet";

    @Inject
    Haptics haptics;

    private SheetCustomerPaymentBinding binding;
    private CustomerProfileViewModel viewModel;
    private long balance;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCustomerPaymentBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(CustomerProfileViewModel.class);
        Customer customer = viewModel.currentCustomer();
        balance = customer == null ? 0L : customer.getBalanceCentavos();
        String owed = PesoFormatter.format(balance);
        binding.customerPayOwes.setText(getString(R.string.customers_pay_owes, owed));
        binding.customerPayFull.setText(getString(R.string.customers_pay_full, owed));
        binding.customerPayFull.setOnClickListener(v -> binding.customerPayAmount.setCentavos(balance));
        binding.customerPayAmount.setOnAmountChangedListener(amount -> {
            refreshAmount();
            refreshGuard();
        });
        binding.customerPayMethods.addOnButtonCheckedListener((group, id, checked) -> {
            binding.customerPayDemoNote.setVisibility(method().isDemo() ? View.VISIBLE : View.GONE);
            refreshGuard();
        });
        DirtyTracker tracker = DirtyTracker.startingWith("null", PaymentMethod.CASH.name());
        guardUnsavedChanges(() -> tracker.isDirty(
                String.valueOf(binding.customerPayAmount.getCentavosOrNull()), method().name()));
        binding.customerPayCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.customerPaySave.setOnClickListener(v -> onSaveClicked());
        observeViewModel();
    }

    @NonNull
    private PaymentMethod method() {
        int id = binding.customerPayMethods.getCheckedButtonId();
        if (id == R.id.customerPayGcash) {
            return PaymentMethod.GCASH;
        }
        if (id == R.id.customerPayMaya) {
            return PaymentMethod.MAYA;
        }
        return PaymentMethod.CASH;
    }

    private void refreshAmount() {
        Long amount = binding.customerPayAmount.getCentavosOrNull();
        binding.customerPayAmount.setErrorText(amount != null && amount > balance
                ? getString(R.string.customers_error_over_balance_amount, PesoFormatter.format(balance))
                : null);
        binding.customerPayError.setVisibility(View.GONE);
    }

    private void onSaveClicked() {
        Long amount = binding.customerPayAmount.getCentavosOrNull();
        PaymentMethod method = method();
        CustomerMessage problem = viewModel.checkPayment(amount, method);
        if (problem != null) {
            showProblem(problem);
            return;
        }
        Customer customer = viewModel.currentCustomer();
        if (customer == null || amount == null) {
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.customers_confirm_action_payment)
                .message(R.string.customers_confirm_payment_message, customer.getName(),
                        PesoFormatter.format(amount),
                        getString(OwnerOrderTexts.paymentMethodLabel(method)),
                        PesoFormatter.format(customer.getBalanceCentavos()),
                        PesoFormatter.format(customer.getBalanceCentavos() - amount))
                .confirmLabel(R.string.customers_action_record_payment)
                .onConfirm(() -> viewModel.recordPayment(amount, method))
                .show();
    }

    private void showProblem(@NonNull CustomerMessage problem) {
        if (problem == CustomerMessage.AMOUNT_NOT_POSITIVE || problem == CustomerMessage.OVER_BALANCE) {
            binding.customerPayAmount.setErrorText(getString(CustomerTexts.message(problem)));
            return;
        }
        binding.customerPayError.setText(CustomerTexts.message(problem));
        binding.customerPayError.setVisibility(View.VISIBLE);
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.customerPaySaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.customerPaySave.setEnabled(!saving);
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                haptics.confirm(binding.getRoot());
                dismiss();
            }
        });
        viewModel.getFormFailures().observe(getViewLifecycleOwner(), event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                showProblem(message);
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
