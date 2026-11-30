package com.h2ok.prannsss.app.ui.owner.inventory;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetInventoryAdjustBinding;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

/** Bottom sheet to correct stock by hand: add or remove, quantity, reason and note. */
public class AdjustSheet extends BaseInventorySheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "InventoryAdjustSheet";

    private SheetInventoryAdjustBinding binding;
    private InventoryItemViewModel viewModel;
    private QuantityUnit unit = QuantityUnit.PIECES;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetInventoryAdjustBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment())
                .get(InventoryItemViewModel.class);
        InventoryItem item = viewModel.getItem().getValue() == null
                ? null : viewModel.getItem().getValue().getData();
        if (item != null) {
            unit = item.getUnit();
        }
        binding.inventoryAdjustQtyLayout.setHint(
                getString(R.string.inventory_adjust_quantity_label, unit.getSymbol()));
        binding.inventoryAdjustQtyInput.setInputType(unit == QuantityUnit.LITERS
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_NUMBER);
        binding.inventoryAdjustQtyInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshWarning();
            }
        });
        binding.inventoryAdjustDirection.addOnButtonCheckedListener(
                (group, checkedId, isChecked) -> refreshWarning());
        binding.inventoryAdjustReasons.setOnCheckedStateChangeListener(
                (group, checkedIds) -> refreshNoteHint());
        DirtyTracker tracker = DirtyTracker.startingWith("", "", String.valueOf(true),
                String.valueOf((Object) null));
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.inventoryAdjustQtyInput),
                textOf(binding.inventoryAdjustNoteInput), String.valueOf(isAdding()),
                String.valueOf(selectedReason())));
        binding.inventoryAdjustCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.inventoryAdjustSave.setOnClickListener(v -> onSaveClicked());
        refreshWarning();
        refreshNoteHint();
        observeViewModel();
    }

    private boolean isAdding() {
        return binding.inventoryAdjustDirection.getCheckedButtonId() != R.id.inventoryAdjustRemove;
    }

    @Nullable
    private AdjustReason selectedReason() {
        int id = binding.inventoryAdjustReasons.getCheckedChipId();
        if (id == R.id.inventoryReasonDamaged) {
            return AdjustReason.DAMAGED;
        }
        if (id == R.id.inventoryReasonLost) {
            return AdjustReason.LOST;
        }
        if (id == R.id.inventoryReasonCount) {
            return AdjustReason.COUNT_CORRECTION;
        }
        if (id == R.id.inventoryReasonOther) {
            return AdjustReason.OTHER;
        }
        return null;
    }

    private void refreshWarning() {
        Quantity result = viewModel.belowZeroResult(isAdding(),
                textOf(binding.inventoryAdjustQtyInput));
        binding.inventoryAdjustWarning.setVisibility(result == null ? View.GONE : View.VISIBLE);
        if (result != null) {
            binding.inventoryAdjustWarningText.setText(getString(
                    R.string.inventory_adjust_below_zero, QuantityFormat.withUnit(result, unit)));
        }
    }

    private void refreshNoteHint() {
        binding.inventoryAdjustNoteLayout.setHint(getString(
                selectedReason() == AdjustReason.OTHER
                        ? R.string.inventory_adjust_note_required_label
                        : R.string.inventory_note_label_optional));
        binding.inventoryAdjustReasonError.setVisibility(View.GONE);
    }

    /** Adding stock saves at once; removing stock asks "Are you sure?" when the form is valid. */
    private void onSaveClicked() {
        if (isAdding()) {
            submit();
            return;
        }
        String typed = textOf(binding.inventoryAdjustQtyInput);
        FormErrors found = viewModel.validateAdjust(false, typed, selectedReason(),
                textOf(binding.inventoryAdjustNoteInput));
        Quantity amount = InventoryInput.parseAmount(typed, unit);
        InventoryItem item = viewModel.getItem().getValue() == null
                ? null : viewModel.getItem().getValue().getData();
        if (!found.isEmpty() || amount == null || item == null) {
            submit();
            return;
        }
        ConfirmDialog.with(requireContext())
                .action(R.string.confirm_action_remove_stock)
                .message(R.string.confirm_remove_stock_message,
                        QuantityFormat.withUnit(amount, unit), item.getName())
                .confirmLabel(R.string.confirm_remove)
                .destructive(true)
                .onConfirm(this::submit)
                .show();
    }

    private void submit() {
        if (binding == null) {
            return;
        }
        FormErrors errors = viewModel.adjust(isAdding(), textOf(binding.inventoryAdjustQtyInput),
                selectedReason(), textOf(binding.inventoryAdjustNoteInput));
        binding.inventoryAdjustQtyLayout.setError(quantityError(errors));
        boolean reasonMissing = errors.has(InventoryInputError.REASON_REQUIRED);
        binding.inventoryAdjustReasonError.setVisibility(reasonMissing ? View.VISIBLE : View.GONE);
        if (reasonMissing) {
            binding.inventoryAdjustReasonError.setText(text(InventoryInputError.REASON_REQUIRED));
        }
        binding.inventoryAdjustNoteLayout.setError(noteError(errors));
    }

    @Nullable
    private String quantityError(@NonNull FormErrors errors) {
        if (errors.has(InventoryInputError.QUANTITY_INVALID)) {
            return text(InventoryInputError.QUANTITY_INVALID);
        }
        if (errors.has(InventoryInputError.QUANTITY_NOT_POSITIVE)) {
            return text(InventoryInputError.QUANTITY_NOT_POSITIVE);
        }
        return null;
    }

    @Nullable
    private String noteError(@NonNull FormErrors errors) {
        if (errors.has(InventoryInputError.NOTE_REQUIRED)) {
            return text(InventoryInputError.NOTE_REQUIRED);
        }
        if (errors.has(InventoryInputError.NOTE_TOO_LONG)) {
            return text(InventoryInputError.NOTE_TOO_LONG);
        }
        return null;
    }

    private String text(InventoryInputError error) {
        return getString(InventoryTexts.inputError(error, unit));
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.inventoryAdjustSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.inventoryAdjustSave.setEnabled(!saving);
        });
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                dismiss();
            }
        });
        viewModel.getFormFailures().observe(getViewLifecycleOwner(), event -> {
            InventoryMessage message = event.consume();
            if (message != null) {
                Snackbar.make(binding.getRoot(), InventoryTexts.message(message),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
