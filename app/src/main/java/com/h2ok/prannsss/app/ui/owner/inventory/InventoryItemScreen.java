package com.h2ok.prannsss.app.ui.owner.inventory;

import android.content.Context;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentInventoryItemBinding;
import com.h2ok.prannsss.app.databinding.ItemInventoryUsedByBinding;
import com.h2ok.prannsss.app.domain.StockLevel;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.StatusChip;
import com.h2ok.prannsss.app.ui.motion.MeterAnimator;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link InventoryItemViewModel} into the item detail layout and forwards the owner's
 * actions to it. The fragment supplies a {@link Host} for what needs a window.
 */
public final class InventoryItemScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /** Opens the stock in sheet. */
        void openStockIn();

        /** Opens the adjust sheet. */
        void openAdjust();
    }

    private final FragmentInventoryItemBinding binding;
    private final InventoryItemViewModel viewModel;
    private final Host host;
    private final Context context;
    private final MovementAdapter historyAdapter;
    private QuantityUnit unit = QuantityUnit.PIECES;

    private InventoryItemScreen(FragmentInventoryItemBinding binding,
            InventoryItemViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.historyAdapter = new MovementAdapter(viewModel.getZone());
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentInventoryItemBinding binding,
            @NonNull InventoryItemViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        InventoryItemScreen screen = new InventoryItemScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.inventoryHistory.setAdapter(historyAdapter);
        binding.inventoryStockInButton.setOnClickListener(v -> host.openStockIn());
        binding.inventoryAdjustButton.setOnClickListener(v -> host.openAdjust());
        binding.inventoryReorderField.setOnSaveListener((view, value) -> {
            FormErrors errors = viewModel.submitReorderLevel(value);
            if (errors.isEmpty()) {
                return true;
            }
            view.setError(context.getString(
                    InventoryTexts.inputError(InventoryInputError.REORDER_INVALID, unit)));
            return false;
        });
        viewModel.getItem().observe(owner, this::renderItem);
        viewModel.getUsedBy().observe(owner, this::renderUsedBy);
        viewModel.getHistory().observe(owner, movements -> {
            historyAdapter.submitList(movements);
            binding.inventoryHistoryEmpty.setVisibility(
                    movements.isEmpty() ? View.VISIBLE : View.GONE);
        });
        viewModel.getMessages().observe(owner, event -> {
            InventoryMessage message = event.consume();
            if (message != null) {
                host.showMessage(InventoryTexts.message(message));
            }
        });
    }

    private void renderItem(UiState<InventoryItem> state) {
        InventoryItem item = state.getData();
        boolean failed = state.getError() != null && item == null;
        binding.inventoryItemContent.setVisibility(item == null ? View.GONE : View.VISIBLE);
        binding.inventoryItemError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.inventoryItemError.setText(ErrorMessages.messageFor(state.getError()));
        }
        if (item == null) {
            return;
        }
        unit = item.getUnit();
        boolean low = StockLevel.of(item) == StockLevel.LOW;
        binding.inventoryItemName.setText(item.getName());
        binding.inventoryItemOnHand.setText(QuantityFormat.plain(item.getOnHand()));
        binding.inventoryItemUnit.setText(item.getUnit().getSymbol());
        binding.inventoryItemChip.setText(
                low ? R.string.inventory_level_low : R.string.inventory_level_ok);
        binding.inventoryItemChip.setTone(low ? StatusChip.Tone.WARNING : StatusChip.Tone.SUCCESS);
        binding.inventoryItemBar.setIndicatorColor(MaterialColors.getColor(binding.getRoot(),
                low ? R.attr.colorWarning : androidx.appcompat.R.attr.colorPrimary));
        MeterAnimator.animateTo(binding.inventoryItemBar, StockLevel.fillPercent(item));
        binding.inventoryReorderField.setLabel(context.getString(
                R.string.inventory_reorder_field_label, item.getUnit().getSymbol()));
        binding.inventoryReorderField.setInputType(item.getUnit() == QuantityUnit.LITERS
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_NUMBER);
        if (!binding.inventoryReorderField.isEditing()) {
            binding.inventoryReorderField.setValue(item.getReorderLevel().toPlainString());
        }
        // The used-by amounts depend on the unit, so draw them again with the loaded item.
        renderUsedBy(viewModel.getUsedBy().getValue());
    }

    private void renderUsedBy(List<UsedByLine> lines) {
        binding.inventoryUsedByList.removeAllViews();
        if (lines == null) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(context);
        for (UsedByLine line : lines) {
            ItemInventoryUsedByBinding row = ItemInventoryUsedByBinding.inflate(inflater,
                    binding.inventoryUsedByList, false);
            row.inventoryUsedByName.setText(line.getProductName());
            row.inventoryUsedByAmount.setText(context.getString(
                    R.string.inventory_used_by_amount, perSaleText(line.getPerSale())));
            binding.inventoryUsedByList.addView(row.getRoot());
        }
        binding.inventoryUsedByEmpty.setVisibility(lines.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String perSaleText(Quantity perSale) {
        return unit == QuantityUnit.PIECES
                ? QuantityFormat.plain(perSale) : QuantityFormat.withUnit(perSale, unit);
    }
}
