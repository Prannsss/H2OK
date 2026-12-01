package com.h2ok.prannsss.app.ui.owner.catalog;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.SheetCatalogPriceBinding;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

/** Bottom sheet for one cell of the price grid: price, "Offered" switch and recipe. */
public class PriceCellSheet extends CatalogSheet {

    /** Fragment tag used when showing the sheet. */
    public static final String TAG = "PriceCellSheet";

    private static final String ARG_SIZE = "catalogSizeId";
    private static final String ARG_TYPE = "catalogTypeId";

    private SheetCatalogPriceBinding binding;
    private CatalogViewModel viewModel;
    private String sizeId;
    private String typeId;
    private boolean priceTouched;

    /**
     * Creates the sheet.
     *
     * @param sizeId the size of the cell's row
     * @param typeId the water type of the cell's column
     * @return the sheet, not yet shown
     */
    @NonNull
    public static PriceCellSheet newInstance(@NonNull String sizeId, @NonNull String typeId) {
        PriceCellSheet sheet = new PriceCellSheet();
        Bundle args = new Bundle();
        args.putString(ARG_SIZE, sizeId);
        args.putString(ARG_TYPE, typeId);
        sheet.setArguments(args);
        return sheet;
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCatalogPriceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = catalogViewModel();
        Bundle args = requireArguments();
        sizeId = args.getString(ARG_SIZE, "");
        typeId = args.getString(ARG_TYPE, "");
        UiState<Catalog> state = viewModel.getState().getValue();
        Catalog catalog = state == null ? null : state.getData();
        ContainerSize size = catalog == null ? null : catalog.findSize(sizeId).orElse(null);
        WaterType type = catalog == null ? null : catalog.findWaterType(typeId).orElse(null);
        if (size == null || type == null) {
            dismiss();
            return;
        }
        binding.catalogPriceTitle.setText(getString(R.string.catalog_sheet_price_title,
                size.getShortName(), type.getName()));
        RefillPrice price = PriceLookup.find(catalog, sizeId, typeId).orElse(null);
        if (savedInstanceState == null) {
            boolean offered = price == null || price.isActive();
            binding.catalogPriceOfferedSwitch.setChecked(offered);
            if (price != null && price.getPriceCentavos() > 0) {
                binding.catalogPricePriceLayout.getEditText().setText(
                        AddonEditSheet.priceInput(price.getPriceCentavos()));
            }
        }
        renderRecipeRow(price);
        onTextChanged(binding.catalogPricePriceLayout.getEditText(), () -> {
            priceTouched = true;
            render();
        });
        binding.catalogPriceOfferedSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!checked && button.isPressed()) {
                confirmNotOffered(size, type);
            }
            render();
        });
        DirtyTracker tracker = DirtyTracker.startingWith(
                price != null && price.getPriceCentavos() > 0
                        ? AddonEditSheet.priceInput(price.getPriceCentavos()) : "",
                String.valueOf(price == null || price.isActive()));
        guardUnsavedChanges(() -> tracker.isDirty(textOf(binding.catalogPricePriceLayout.getEditText()),
                String.valueOf(binding.catalogPriceOfferedSwitch.isChecked())));
        binding.catalogPriceCancel.setOnClickListener(v -> closeAskingIfDirty());
        binding.catalogPriceSave.setOnClickListener(v -> submit());
        binding.catalogPriceRecipeRow.setOnClickListener(v -> {
            Host host = host();
            if (host != null) {
                host.openRecipe(RecipeTargetKind.PRICE, sizeId, typeId);
                dismiss();
            }
        });
        observeWrites(binding.getRoot(), binding.catalogPriceSave, binding.catalogPriceSaving);
        render();
    }

    /** Turning "Offered" off asks first; cancelling puts the switch back on. */
    private void confirmNotOffered(@NonNull ContainerSize size, @NonNull WaterType type) {
        ConfirmDialog.with(requireContext())
                .action(R.string.confirm_action_turn_off_price, size.getShortName(), type.getName())
                .message(R.string.confirm_catalog_price_message, size.getShortName(),
                        type.getName())
                .confirmLabel(R.string.confirm_turn_off)
                .destructive(true)
                .onConfirm(this::render)
                .onCancel(() -> {
                    if (binding != null) {
                        binding.catalogPriceOfferedSwitch.setChecked(true);
                    }
                })
                .show();
    }

    private void renderRecipeRow(@Nullable RefillPrice price) {
        int count = price == null ? 0 : price.getRecipe().getItems().size();
        binding.catalogPriceRecipeSummary.setText(count == 0
                ? getString(R.string.catalog_recipe_row_none)
                : getResources().getQuantityString(R.plurals.catalog_recipe_row_count, count, count));
    }

    private void submit() {
        FormErrors errors = viewModel.savePrice(sizeId, typeId,
                textOf(binding.catalogPricePriceLayout.getEditText()), binding.catalogPriceOfferedSwitch.isChecked());
        if (!errors.isValid()) {
            priceTouched = true;
            render();
        }
    }

    private void render() {
        boolean offered = binding.catalogPriceOfferedSwitch.isChecked();
        FormErrors errors = CatalogValidator.priceCellErrors(
                textOf(binding.catalogPricePriceLayout.getEditText()), offered);
        binding.catalogPricePriceLayout.setEnabled(offered);
        binding.catalogPricePriceLayout.setError(offered && priceTouched && errors.getAmount() != null
                ? errorText(requireContext(), errors.getAmount(), true) : null);
        boolean busy = Boolean.TRUE.equals(viewModel.getSaving().getValue());
        binding.catalogPriceSave.setEnabled(errors.isValid() && !busy);
        refreshDiscardGuard();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
