package com.h2ok.prannsss.app.ui.owner.catalog;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetCatalogWaterBinding;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;

/** Bottom sheet to add a water type or rename one. */
public class WaterTypeEditSheet extends CatalogSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "WaterTypeEditSheet";

    private SheetCatalogWaterBinding binding;
    private CatalogViewModel viewModel;
    private boolean nameTouched;

    /**
     * Creates the sheet.
     *
     * @param typeId the water type to edit, or null to add a new one
     * @return the sheet, not yet shown
     */
    @NonNull
    public static WaterTypeEditSheet newInstance(@Nullable String typeId) {
        WaterTypeEditSheet sheet = new WaterTypeEditSheet();
        sheet.setArguments(argsFor(typeId));
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCatalogWaterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = catalogViewModel();
        String id = editedId();
        binding.catalogWaterTitle.setText(id == null
                ? R.string.catalog_sheet_water_add : R.string.catalog_sheet_water_edit);
        if (savedInstanceState == null && id != null) {
            prefill(id);
        }
        onTextChanged(binding.catalogWaterNameInput, () -> {
            nameTouched = true;
            render();
        });
        DirtyTracker tracker = DirtyTracker.startingWith(savedName(id));
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.catalogWaterNameInput)));
        binding.catalogWaterCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.catalogWaterSave.setOnClickListener(v -> submit(id));
        observeWrites(binding.getRoot(), binding.catalogWaterSave, binding.catalogWaterSaving);
        render();
    }

    @NonNull
    private String savedName(@Nullable String id) {
        UiState<Catalog> state = viewModel.getState().getValue();
        WaterType type = id == null || state == null || state.getData() == null
                ? null : state.getData().findWaterType(id).orElse(null);
        return type == null ? "" : type.getName();
    }

    private void prefill(String id) {
        UiState<Catalog> state = viewModel.getState().getValue();
        WaterType type = state == null || state.getData() == null
                ? null : state.getData().findWaterType(id).orElse(null);
        if (type == null) {
            dismiss();
            return;
        }
        binding.catalogWaterNameInput.setText(type.getName());
    }

    private void submit(@Nullable String id) {
        FormErrors errors = viewModel.saveWaterType(id, textOf(binding.catalogWaterNameInput));
        if (!errors.isValid()) {
            nameTouched = true;
            render();
        }
    }

    private void render() {
        FormErrors errors = CatalogValidator.waterTypeErrors(textOf(binding.catalogWaterNameInput));
        binding.catalogWaterNameLayout.setError(nameTouched && errors.getName() != null
                ? nameErrorText(requireContext(), errors.getName()) : null);
        boolean busy = Boolean.TRUE.equals(viewModel.getSaving().getValue());
        binding.catalogWaterSave.setEnabled(errors.isValid() && !busy);
        refreshDiscardGuard();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
