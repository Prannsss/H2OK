package com.h2ok.prannsss.app.ui.owner.catalog;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetCatalogSizeBinding;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;

/** Bottom sheet to add a container size or edit one: name, short name and liters. */
public class SizeEditSheet extends CatalogSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "SizeEditSheet";

    private SheetCatalogSizeBinding binding;
    private CatalogViewModel viewModel;
    private boolean nameTouched;
    private boolean shortNameTouched;
    private boolean litersTouched;

    /**
     * Creates the sheet.
     *
     * @param sizeId the size to edit, or null to add a new one
     * @return the sheet, not yet shown
     */
    @NonNull
    public static SizeEditSheet newInstance(@Nullable String sizeId) {
        SizeEditSheet sheet = new SizeEditSheet();
        sheet.setArguments(argsFor(sizeId));
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCatalogSizeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = catalogViewModel();
        String id = editedId();
        binding.catalogSizeTitle.setText(id == null
                ? R.string.catalog_sheet_size_add : R.string.catalog_sheet_size_edit);
        if (savedInstanceState == null && id != null) {
            prefill(id);
        }
        onTextChanged(binding.catalogSizeNameInput, () -> {
            nameTouched = true;
            render();
        });
        onTextChanged(binding.catalogSizeShortNameInput, () -> {
            shortNameTouched = true;
            render();
        });
        onTextChanged(binding.catalogSizeLitersInput, () -> {
            litersTouched = true;
            render();
        });
        DirtyTracker tracker = savedValues(id);
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.catalogSizeNameInput),
                textOf(binding.catalogSizeShortNameInput), textOf(binding.catalogSizeLitersInput)));
        binding.catalogSizeCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.catalogSizeSave.setOnClickListener(v -> submit(id));
        observeWrites(binding.getRoot(), binding.catalogSizeSave, binding.catalogSizeSaving);
        render();
    }

    @NonNull
    private DirtyTracker savedValues(@Nullable String id) {
        UiState<Catalog> state = viewModel.getState().getValue();
        ContainerSize size = id == null || state == null || state.getData() == null
                ? null : state.getData().findSize(id).orElse(null);
        return size == null ? DirtyTracker.startingWith("", "", "")
                : DirtyTracker.startingWith(size.getName(), size.getShortName(),
                        size.getLiters().toPlainString());
    }

    private void prefill(String id) {
        UiState<Catalog> state = viewModel.getState().getValue();
        ContainerSize size = state == null || state.getData() == null
                ? null : state.getData().findSize(id).orElse(null);
        if (size == null) {
            dismiss();
            return;
        }
        binding.catalogSizeNameInput.setText(size.getName());
        binding.catalogSizeShortNameInput.setText(size.getShortName());
        binding.catalogSizeLitersInput.setText(size.getLiters().toPlainString());
    }

    private void submit(@Nullable String id) {
        FormErrors errors = viewModel.saveSize(id, textOf(binding.catalogSizeNameInput),
                textOf(binding.catalogSizeShortNameInput), textOf(binding.catalogSizeLitersInput));
        if (!errors.isValid()) {
            nameTouched = true;
            shortNameTouched = true;
            litersTouched = true;
            render();
        }
    }

    private void render() {
        FormErrors errors = CatalogValidator.sizeErrors(textOf(binding.catalogSizeNameInput),
                textOf(binding.catalogSizeShortNameInput), textOf(binding.catalogSizeLitersInput));
        binding.catalogSizeNameLayout.setError(nameTouched && errors.getName() != null
                ? nameErrorText(requireContext(), errors.getName()) : null);
        binding.catalogSizeShortNameLayout.setError(shortNameTouched && errors.getShortName() != null
                ? nameErrorText(requireContext(), errors.getShortName()) : null);
        binding.catalogSizeLitersLayout.setError(litersTouched && errors.getAmount() != null
                ? errorText(requireContext(), errors.getAmount(), false) : null);
        boolean busy = Boolean.TRUE.equals(viewModel.getSaving().getValue());
        binding.catalogSizeSave.setEnabled(errors.isValid() && !busy);
        refreshDiscardGuard();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
