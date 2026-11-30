package com.h2ok.prannsss.app.ui.owner.sales;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetVoidSaleBinding;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.components.SheetDiscardGuard;

import java.util.Set;

/**
 * Bottom sheet to void a sale: choose a reason (Other needs a note), then confirm in a red
 * "Are you sure?" dialog. Shares the receipt screen's view model.
 */
public class VoidSheet extends BottomSheetDialogFragment {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "SaleVoidSheet";

    private SheetVoidSaleBinding binding;
    private SaleReceiptViewModel viewModel;
    private SheetDiscardGuard discardGuard;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return dialog;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetVoidSaleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment())
                .get(SaleReceiptViewModel.class);
        UiState<ReceiptModel> state = viewModel.getReceipt().getValue();
        ReceiptModel receipt = state == null ? null : state.getData();
        if (receipt != null) {
            binding.voidSubtitle.setText(getString(R.string.sales_void_subtitle,
                    numberLabel(receipt)));
        }
        binding.voidReasons.setOnCheckedStateChangeListener((group, checkedIds) -> {
            refreshNoteHint();
            refreshGuard();
        });
        binding.voidNoteInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshGuard();
            }
        });
        DirtyTracker tracker = DirtyTracker.startingWith("", String.valueOf((Object) null));
        discardGuard = SheetDiscardGuard.attach(this,
                () -> tracker.isDirty(noteText(), String.valueOf(selectedReason())));
        binding.voidCancel.setOnClickListener(v -> discardGuard.requestClose());
        binding.voidConfirm.setOnClickListener(v -> onVoidClicked());
        refreshNoteHint();
        observeViewModel();
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetBehavior<?> behavior = ((BottomSheetDialog) dialog).getBehavior();
            behavior.setSkipCollapsed(true);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    @Nullable
    private VoidReason selectedReason() {
        int id = binding.voidReasons.getCheckedChipId();
        if (id == R.id.voidReasonWrongItem) {
            return VoidReason.WRONG_ITEM;
        }
        if (id == R.id.voidReasonWrongAmount) {
            return VoidReason.WRONG_AMOUNT;
        }
        if (id == R.id.voidReasonCustomerReturned) {
            return VoidReason.CUSTOMER_RETURNED;
        }
        if (id == R.id.voidReasonOther) {
            return VoidReason.OTHER;
        }
        return null;
    }

    private String noteText() {
        return binding.voidNoteInput.getText() == null
                ? "" : binding.voidNoteInput.getText().toString();
    }

    private void refreshGuard() {
        if (discardGuard != null) {
            discardGuard.refresh();
        }
    }

    private void refreshNoteHint() {
        VoidReason reason = selectedReason();
        binding.voidNoteLayout.setHint(getString(reason != null && reason.requiresNote()
                ? R.string.sales_void_note_required : R.string.sales_void_note_optional));
        binding.voidReasonError.setVisibility(View.GONE);
        binding.voidNoteLayout.setError(null);
    }

    /** Checks the form, then asks "Are you sure you want to void ...?" before saving. */
    private void onVoidClicked() {
        VoidReason reason = selectedReason();
        Set<VoidInputError> errors = viewModel.validateVoid(reason, noteText());
        showErrors(errors);
        if (!errors.isEmpty()) {
            return;
        }
        UiState<ReceiptModel> state = viewModel.getReceipt().getValue();
        ReceiptModel receipt = state == null ? null : state.getData();
        if (receipt == null) {
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.sales_void_confirm_action, numberLabel(receipt))
                .message(R.string.sales_void_confirm_message)
                .confirmLabel(R.string.sales_void_confirm_button)
                .destructive(true)
                .onConfirm(this::submit)
                .show();
    }

    private void submit() {
        if (binding == null) {
            return;
        }
        showErrors(viewModel.voidSale(selectedReason(), noteText()));
    }

    private void showErrors(Set<VoidInputError> errors) {
        binding.voidReasonError.setVisibility(
                errors.contains(VoidInputError.REASON_REQUIRED) ? View.VISIBLE : View.GONE);
        String noteError = null;
        if (errors.contains(VoidInputError.NOTE_REQUIRED)) {
            noteError = getString(R.string.sales_void_error_note_required);
        } else if (errors.contains(VoidInputError.NOTE_TOO_LONG)) {
            noteError = getString(R.string.sales_void_error_note_too_long);
        }
        binding.voidNoteLayout.setError(noteError);
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.voidSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.voidConfirm.setEnabled(!saving);
        });
        viewModel.getVoidSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getVoidFailures().observe(getViewLifecycleOwner(), event -> {
            SalesMessage message = event.consume();
            if (message != null) {
                Snackbar.make(binding.getRoot(), SalesTexts.message(message),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private String numberLabel(ReceiptModel receipt) {
        return receipt.getNumberText();
    }

    @Override
    public void onDestroyView() {
        discardGuard = null;
        binding = null;
        super.onDestroyView();
    }
}
