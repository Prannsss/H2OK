package com.h2ok.prannsss.app.ui.owner.catalog;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetCatalogAddonBinding;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;

/** Bottom sheet to add an add-on product or edit one: name, price and recipe. */
public class AddonEditSheet extends CatalogSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "AddonEditSheet";

    private SheetCatalogAddonBinding binding;
    private CatalogViewModel viewModel;
    private boolean nameTouched;
    private boolean priceTouched;

    /**
     * Creates the sheet.
     *
     * @param addonId the add-on to edit, or null to add a new one
     * @return the sheet, not yet shown
     */
    @NonNull
    public static AddonEditSheet newInstance(@Nullable String addonId) {
        AddonEditSheet sheet = new AddonEditSheet();
        sheet.setArguments(argsFor(addonId));
        return sheet;
    }

    /**
     * Returns a price as typed into a price field: pesos without the peso sign.
     *
     * @param centavos the price
     * @return for example {@code 200} or {@code 200.50}
     */
    @NonNull
    static String priceInput(long centavos) {
        return PesoFormatter.format(centavos).replace(PesoFormatter.PESO_SIGN, "");
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCatalogAddonBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = catalogViewModel();
        String id = editedId();
        binding.catalogAddonTitle.setText(id == null
                ? R.string.catalog_sheet_addon_add : R.string.catalog_sheet_addon_edit);
        AddonProduct existing = find(id);
        if (id != null && existing == null) {
            dismiss();
            return;
        }
        if (savedInstanceState == null && existing != null) {
            binding.catalogAddonNameInput.setText(existing.getName());
            binding.catalogAddonPriceLayout.getEditText().setText(priceInput(existing.getPriceCentavos()));
        }
        renderRecipeRow(existing);
        onTextChanged(binding.catalogAddonNameInput, () -> {
            nameTouched = true;
            render();
        });
        onTextChanged(binding.catalogAddonPriceLayout.getEditText(), () -> {
            priceTouched = true;
            render();
        });
        DirtyTracker tracker = existing == null ? DirtyTracker.startingWith("", "")
                : DirtyTracker.startingWith(existing.getName(),
                        priceInput(existing.getPriceCentavos()));
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.catalogAddonNameInput),
                textOf(binding.catalogAddonPriceLayout.getEditText())));
        binding.catalogAddonCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.catalogAddonSave.setOnClickListener(v -> submit(id));
        observeWrites(binding.getRoot(), binding.catalogAddonSave, binding.catalogAddonSaving);
        render();
    }

    @Nullable
    private AddonProduct find(@Nullable String id) {
        UiState<Catalog> state = viewModel.getState().getValue();
        if (id == null || state == null || state.getData() == null) {
            return null;
        }
        return state.getData().findAddon(id).orElse(null);
    }

    private void renderRecipeRow(@Nullable AddonProduct existing) {
        if (existing == null) {
            binding.catalogAddonRecipeRow.setEnabled(false);
            binding.catalogAddonRecipeRow.setAlpha(0.6f);
            binding.catalogAddonRecipeSummary.setText(R.string.catalog_recipe_row_save_first);
            return;
        }
        int count = existing.getRecipe().getItems().size();
        binding.catalogAddonRecipeSummary.setText(count == 0
                ? getString(R.string.catalog_recipe_row_none)
                : getResources().getQuantityString(R.plurals.catalog_recipe_row_count, count, count));
        binding.catalogAddonRecipeRow.setOnClickListener(v -> {
            Host host = host();
            if (host != null) {
                host.openRecipe(RecipeTargetKind.ADDON, existing.getId(), null);
                dismiss();
            }
        });
    }

    private void submit(@Nullable String id) {
        FormErrors errors = viewModel.saveAddon(id, textOf(binding.catalogAddonNameInput),
                textOf(binding.catalogAddonPriceLayout.getEditText()));
        if (!errors.isValid()) {
            nameTouched = true;
            priceTouched = true;
            render();
        }
    }

    private void render() {
        FormErrors errors = CatalogValidator.addonErrors(textOf(binding.catalogAddonNameInput),
                textOf(binding.catalogAddonPriceLayout.getEditText()));
        binding.catalogAddonNameLayout.setError(nameTouched && errors.getName() != null
                ? nameErrorText(requireContext(), errors.getName()) : null);
        binding.catalogAddonPriceLayout.setError(priceTouched && errors.getAmount() != null
                ? errorText(requireContext(), errors.getAmount(), true) : null);
        boolean busy = Boolean.TRUE.equals(viewModel.getSaving().getValue());
        binding.catalogAddonSave.setEnabled(errors.isValid() && !busy);
        refreshDiscardGuard();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
