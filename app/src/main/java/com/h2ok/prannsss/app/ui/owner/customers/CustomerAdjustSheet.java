package com.h2ok.prannsss.app.ui.owner.customers;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetCustomerAdjustBinding;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

/**
 * Bottom sheet to correct what a customer owes: raise or lower it by an amount, with a reason
 * (and a note, which Other requires). It always asks "Are you sure?" first, in red when it lowers
 * what is owed.
 */
public class CustomerAdjustSheet extends BaseCustomerSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "CustomerAdjustSheet";

    private SheetCustomerAdjustBinding binding;
    private CustomerProfileViewModel viewModel;
    private long balance;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCustomerAdjustBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment()).get(CustomerProfileViewModel.class);
        Customer customer = viewModel.currentCustomer();
        balance = customer == null ? 0L : customer.getBalanceCentavos();
        binding.customerAdjustOwes.setText(getString(R.string.customers_pay_owes,
                PesoFormatter.format(balance)));
        binding.customerAdjustAmount.setOnAmountChangedListener(amount -> {
            refreshPreview();
            refreshGuard();
        });
        binding.customerAdjustDirection.addOnButtonCheckedListener((group, id, checked) -> {
            refreshPreview();
            refreshGuard();
        });
        binding.customerAdjustReasons.setOnCheckedStateChangeListener((group, ids) -> {
            refreshNoteHint();
            refreshGuard();
        });
        binding.customerAdjustNoteInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                binding.customerAdjustNoteLayout.setError(null);
                refreshGuard();
            }
        });
        DirtyTracker tracker = DirtyTracker.startingWith("null", "true", "null", "");
        guardUnsavedChanges(() -> tracker.isDirty(
                String.valueOf(binding.customerAdjustAmount.getCentavosOrNull()),
                String.valueOf(isLowering()), String.valueOf(selectedReason()),
                textOf(binding.customerAdjustNoteInput)));
        binding.customerAdjustCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.customerAdjustSave.setOnClickListener(v -> onSaveClicked());
        refreshPreview();
        refreshNoteHint();
        observeViewModel();
    }

    private boolean isLowering() {
        return binding.customerAdjustDirection.getCheckedButtonId() != R.id.customerAdjustRaise;
    }

    @Nullable
    private CreditAdjustReason selectedReason() {
        int id = binding.customerAdjustReasons.getCheckedChipId();
        if (id == R.id.customerReasonCorrection) {
            return CreditAdjustReason.CORRECTION;
        }
        if (id == R.id.customerReasonForgiven) {
            return CreditAdjustReason.FORGIVEN;
        }
        if (id == R.id.customerReasonReturned) {
            return CreditAdjustReason.RETURNED_ITEM;
        }
        if (id == R.id.customerReasonOther) {
            return CreditAdjustReason.OTHER;
        }
        return null;
    }

    @Nullable
    private Long signedAmount() {
        Long amount = binding.customerAdjustAmount.getCentavosOrNull();
        if (amount == null) {
            return null;
        }
        return isLowering() ? -amount : amount;
    }

    private void refreshPreview() {
        Long signed = signedAmount();
        binding.customerAdjustError.setVisibility(View.GONE);
        binding.customerAdjustAmount.setErrorText(null);
        if (signed == null || signed == 0L) {
            binding.customerAdjustPreview.setText("");
            return;
        }
        long next = balance + signed;
        if (next < 0L) {
            binding.customerAdjustAmount.setErrorText(getString(R.string.customers_error_below_zero_amount,
                    PesoFormatter.format(balance)));
            binding.customerAdjustPreview.setText("");
            return;
        }
        binding.customerAdjustPreview.setText(getString(R.string.customers_adjust_preview,
                PesoFormatter.format(balance), PesoFormatter.format(next)));
    }

    private void refreshNoteHint() {
        binding.customerAdjustNoteLayout.setHint(getString(selectedReason() == CreditAdjustReason.OTHER
                ? R.string.customers_adjust_note_required : R.string.customers_adjust_note_optional));
        binding.customerAdjustError.setVisibility(View.GONE);
    }

    private void onSaveClicked() {
        Long signed = signedAmount();
        CreditAdjustReason reason = selectedReason();
        String note = textOf(binding.customerAdjustNoteInput);
        CustomerMessage problem = viewModel.checkAdjustment(reason, signed, note);
        if (problem != null) {
            showProblem(problem);
            return;
        }
        Customer customer = viewModel.currentCustomer();
        if (customer == null || signed == null || reason == null) {
            return;
        }
        boolean lowering = signed < 0L;
        String amount = PesoFormatter.format(Math.abs(signed));
        String reasonText = getString(CustomerTexts.reasonLabel(reason));
        ConfirmDialog.Builder dialog = ConfirmDialog.with(requireContext());
        if (lowering) {
            dialog.action(R.string.customers_confirm_action_lower, customer.getName())
                    .message(R.string.customers_confirm_lower_message, amount, reasonText,
                            PesoFormatter.format(balance), PesoFormatter.format(balance + signed))
                    .confirmLabel(R.string.customers_confirm_lower);
        } else {
            dialog.action(R.string.customers_confirm_action_raise, customer.getName())
                    .message(R.string.customers_confirm_raise_message, amount, reasonText,
                            PesoFormatter.format(balance), PesoFormatter.format(balance + signed))
                    .confirmLabel(R.string.customers_confirm_raise);
        }
        dialog.destructive(lowering)
                .onConfirm(() -> viewModel.adjust(reason, signed, note))
                .show();
    }

    private void showProblem(@NonNull CustomerMessage problem) {
        switch (problem) {
            case AMOUNT_ZERO:
            case AMOUNT_NOT_POSITIVE:
            case BELOW_ZERO:
                binding.customerAdjustAmount.setErrorText(getString(CustomerTexts.message(problem)));
                break;
            case NOTE_REQUIRED:
            case NOTE_TOO_LONG:
                binding.customerAdjustNoteLayout.setError(getString(CustomerTexts.message(problem)));
                break;
            default:
                binding.customerAdjustError.setText(CustomerTexts.message(problem));
                binding.customerAdjustError.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.customerAdjustSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.customerAdjustSave.setEnabled(!saving);
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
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
