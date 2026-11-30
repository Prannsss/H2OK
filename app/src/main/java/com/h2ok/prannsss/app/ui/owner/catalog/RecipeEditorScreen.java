package com.h2ok.prannsss.app.ui.owner.catalog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentCatalogRecipeEditorBinding;
import com.h2ok.prannsss.app.databinding.ItemCatalogRecipeRowBinding;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Renders {@link RecipeEditorViewModel} into the recipe editor layout and forwards the typed
 * quantities to it. The fragment supplies a {@link Host} for the Snackbar and for closing.
 */
public final class RecipeEditorScreen {

    private static final int MAX_PIECES = 999;
    private static final long MILLI_PER_PIECE = 1_000L;

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /** Closes the editor after the recipe was saved. */
        void closeSaved();
    }

    private final FragmentCatalogRecipeEditorBinding binding;
    private final RecipeEditorViewModel viewModel;
    private final Host host;
    private final Context context;
    private final Map<String, ItemCatalogRecipeRowBinding> rows = new HashMap<>();
    private boolean rowsBuilt;

    private RecipeEditorScreen(FragmentCatalogRecipeEditorBinding binding,
            RecipeEditorViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentCatalogRecipeEditorBinding binding,
            @NonNull RecipeEditorViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        new RecipeEditorScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host")).setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.catalogRecipeSave.setOnClickListener(v -> viewModel.save());
        viewModel.getData().observe(owner, this::renderData);
        viewModel.getForm().observe(owner, this::renderForm);
        viewModel.getMessages().observe(owner, event -> {
            CatalogMessage message = event.consume();
            if (message == CatalogMessage.SAVED) {
                host.closeSaved();
            } else if (message != null) {
                host.showMessage(CatalogScreen.messageText(message));
            }
        });
    }

    private void renderData(UiState<RecipeEditorData> state) {
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        boolean ready = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.catalogRecipeProgress.setVisibility(
                state.isLoading() ? View.VISIBLE : View.INVISIBLE);
        binding.catalogRecipeError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.catalogRecipeScroll.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.catalogRecipeSave.setVisibility(ready ? View.VISIBLE : View.GONE);
        if (failed) {
            AppError error = Objects.requireNonNull(state.getError(), "error");
            binding.catalogRecipeErrorText.setText(ErrorMessages.messageFor(error));
        }
        if (ready && !rowsBuilt) {
            rowsBuilt = true;
            buildRows(state.getData());
        }
    }

    private void buildRows(RecipeEditorData data) {
        binding.catalogRecipeSubtitle.setText(
                context.getString(R.string.catalog_recipe_subtitle, data.getTargetName()));
        binding.catalogRecipeEmpty.setVisibility(data.getItems().isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (InventoryItem item : data.getItems()) {
            ItemCatalogRecipeRowBinding row = ItemCatalogRecipeRowBinding.inflate(
                    inflater, binding.catalogRecipeRows, false);
            row.catalogRecipeItemName.setText(item.getName());
            Quantity current = viewModel.currentQuantity(item.getId());
            if (item.getUnit() == QuantityUnit.PIECES) {
                row.catalogRecipeItemUnit.setText(R.string.catalog_recipe_unit_pieces);
                row.catalogRecipeStepper.setVisibility(View.VISIBLE);
                row.catalogRecipeStepper.setMaxValue(MAX_PIECES);
                row.catalogRecipeStepper.setValue((int) Math.min(MAX_PIECES,
                        current.getMilli() / MILLI_PER_PIECE));
                row.catalogRecipeStepper.setOnValueChangeListener(
                        (view, value) -> viewModel.setQuantity(item.getId(), String.valueOf(value)));
            } else {
                row.catalogRecipeItemUnit.setText(R.string.catalog_recipe_unit_liters);
                row.catalogRecipeLitersLayout.setVisibility(View.VISIBLE);
                row.catalogRecipeLitersInput.setText(
                        current.isZero() ? "" : current.toPlainString());
                row.catalogRecipeLitersInput.addTextChangedListener(new SimpleWatcher(
                        text -> viewModel.setQuantity(item.getId(), text)));
            }
            rows.put(item.getId(), row);
            binding.catalogRecipeRows.addView(row.getRoot());
        }
    }

    private void renderForm(RecipeFormState form) {
        binding.catalogRecipeSave.setEnabled(form.canSave());
        binding.catalogRecipeProgress.setVisibility(form.isSaving() ? View.VISIBLE : View.INVISIBLE);
        for (Map.Entry<String, ItemCatalogRecipeRowBinding> entry : rows.entrySet()) {
            ItemCatalogRecipeRowBinding row = entry.getValue();
            row.catalogRecipeLitersLayout.setError(form.isInvalid(entry.getKey())
                    ? context.getString(R.string.catalog_recipe_error_quantity) : null);
        }
    }

    /** A text watcher that reports the text after every change. */
    private static final class SimpleWatcher implements android.text.TextWatcher {

        /** Receives the new text. */
        @FunctionalInterface
        interface OnText {
            void onText(@NonNull String text);
        }

        private final OnText listener;

        SimpleWatcher(OnText listener) {
            this.listener = listener;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            // Not needed.
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            // Not needed.
        }

        @Override
        public void afterTextChanged(android.text.Editable s) {
            listener.onText(s.toString());
        }
    }
}
