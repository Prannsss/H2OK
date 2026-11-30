package com.h2ok.prannsss.app.ui.owner.inventory;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetInventoryItemBinding;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;

/** Bottom sheet to add a new inventory item: name, unit and reorder level. */
public class ItemSheet extends BaseInventorySheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "InventoryItemSheet";

    private SheetInventoryItemBinding binding;
    private InventoryListViewModel viewModel;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetInventoryItemBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment())
                .get(InventoryListViewModel.class);
        binding.inventoryItemUnitGroup.addOnButtonCheckedListener(
                (group, checkedId, isChecked) -> applyUnit());
        applyUnit();
        DirtyTracker tracker = DirtyTracker.startingWith("", QuantityUnit.PIECES.name(), "");
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.inventoryItemNameInput),
                selectedUnit().name(), textOf(binding.inventoryItemReorderInput)));
        binding.inventoryItemCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.inventoryItemSave.setOnClickListener(v -> submit());
        observeViewModel();
    }

    private QuantityUnit selectedUnit() {
        return binding.inventoryItemUnitGroup.getCheckedButtonId() == R.id.inventoryItemUnitLiters
                ? QuantityUnit.LITERS : QuantityUnit.PIECES;
    }

    private void applyUnit() {
        int type = selectedUnit() == QuantityUnit.LITERS
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_NUMBER;
        binding.inventoryItemReorderInput.setInputType(type);
    }

    private void submit() {
        QuantityUnit unit = selectedUnit();
        FormErrors errors = viewModel.addItem(textOf(binding.inventoryItemNameInput), unit,
                textOf(binding.inventoryItemReorderInput));
        binding.inventoryItemNameLayout.setError(nameError(errors));
        binding.inventoryItemReorderLayout.setError(
                errors.has(InventoryInputError.REORDER_INVALID)
                        ? getString(InventoryTexts.inputError(
                                InventoryInputError.REORDER_INVALID, unit))
                        : null);
    }

    @Nullable
    private String nameError(@NonNull FormErrors errors) {
        if (errors.has(InventoryInputError.NAME_EMPTY)) {
            return getString(InventoryTexts.inputError(InventoryInputError.NAME_EMPTY,
                    QuantityUnit.PIECES));
        }
        if (errors.has(InventoryInputError.NAME_TOO_LONG)) {
            return getString(InventoryTexts.inputError(InventoryInputError.NAME_TOO_LONG,
                    QuantityUnit.PIECES));
        }
        return null;
    }

    private void observeViewModel() {
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            binding.inventoryItemSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.inventoryItemSave.setEnabled(!saving);
        });
        viewModel.getItemAdded().observe(getViewLifecycleOwner(), event -> {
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
