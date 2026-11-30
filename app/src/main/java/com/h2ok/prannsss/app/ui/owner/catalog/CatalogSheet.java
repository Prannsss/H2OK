package com.h2ok.prannsss.app.ui.owner.catalog;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.components.SheetDiscardGuard;

import java.util.Objects;

/**
 * Base of the catalog edit sheets. A sheet lives inside the catalog fragment and shares its
 * {@link CatalogViewModel}: it closes when a write it started succeeds and shows the error in
 * place when it fails.
 */
public abstract class CatalogSheet extends BottomSheetDialogFragment {

    /** Argument holding the id of the item to edit; absent when adding. */
    protected static final String ARG_ID = "catalogSheetId";

    /** What a sheet needs from the screen that shows it. */
    public interface Host {
        /**
         * Opens the recipe editor of a price pair or add-on.
         *
         * @param kind what the recipe belongs to
         * @param primaryId the size id, or the add-on id
         * @param secondaryId the water type id for a price pair, otherwise null
         */
        void openRecipe(@NonNull RecipeTargetKind kind, @NonNull String primaryId,
                @Nullable String secondaryId);
    }

    /** Receives text changes of an input. */
    @FunctionalInterface
    protected interface OnTextChanged {
        /** Called after every change of the text. */
        void onChanged();
    }

    @Nullable
    private SheetDiscardGuard discardGuard;

    /**
     * Makes the sheet ask "Discard your changes?" before it closes with unsaved changes. Call it
     * once from onViewCreated, after the fields are filled.
     *
     * @param source tells whether the fields differ from what they started with
     */
    protected void guardUnsavedChanges(@NonNull SheetDiscardGuard.DirtySource source) {
        discardGuard = SheetDiscardGuard.attach(this, source);
    }

    /** Closes the sheet, asking first when it holds unsaved changes. For the Cancel button. */
    protected void closeAskingIfDirty() {
        if (discardGuard != null) {
            discardGuard.requestClose();
        } else {
            dismiss();
        }
    }

    /** Tells the guard that the fields changed. Call it after every change of a field. */
    protected void refreshDiscardGuard() {
        if (discardGuard != null) {
            discardGuard.refresh();
        }
    }

    @Override
    public void onDestroyView() {
        discardGuard = null;
        super.onDestroyView();
    }

    /** Returns the catalog view model of the parent fragment. */
    @NonNull
    protected CatalogViewModel catalogViewModel() {
        return new ViewModelProvider(requireParentFragment()).get(CatalogViewModel.class);
    }

    /** Returns the screen that shows the sheet, or null when it cannot open recipes. */
    @Nullable
    protected Host host() {
        Fragment parent = getParentFragment();
        return parent instanceof Host ? (Host) parent : null;
    }

    /** Returns the id of the item being edited, or null when adding. */
    @Nullable
    protected String editedId() {
        Bundle args = getArguments();
        return args == null ? null : args.getString(ARG_ID);
    }

    /**
     * Builds the arguments of a sheet.
     *
     * @param id the item to edit, or null to add one
     * @return the arguments
     */
    @NonNull
    protected static Bundle argsFor(@Nullable String id) {
        Bundle args = new Bundle();
        if (id != null) {
            args.putString(ARG_ID, id);
        }
        return args;
    }

    /**
     * Closes the sheet on a successful write and shows other results in place; also shows
     * progress while a write runs.
     *
     * @param root a view of the sheet, hosts the Snackbar
     * @param save the save button, disabled while a write runs
     * @param progress the progress bar
     */
    protected void observeWrites(@NonNull View root, @NonNull MaterialButton save,
            @NonNull LinearProgressIndicator progress) {
        CatalogViewModel viewModel = catalogViewModel();
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> {
            boolean busy = Boolean.TRUE.equals(saving);
            progress.setVisibility(busy ? View.VISIBLE : View.GONE);
            if (busy) {
                save.setEnabled(false);
            }
        });
        viewModel.getSheetResults().observe(getViewLifecycleOwner(), event -> {
            CatalogMessage message = event.consume();
            if (message == CatalogMessage.SAVED) {
                dismiss();
            } else if (message != null) {
                Snackbar.make(root, CatalogScreen.messageText(message), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Calls a function after every change of an input's text.
     *
     * @param input the input
     * @param callback what to call
     */
    protected static void onTextChanged(@NonNull TextInputEditText input,
            @NonNull OnTextChanged callback) {
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Not needed.
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Not needed.
            }

            @Override
            public void afterTextChanged(Editable s) {
                callback.onChanged();
            }
        });
    }

    /** Returns the text of an input, empty when none. */
    @NonNull
    protected static String textOf(@NonNull TextInputEditText input) {
        Editable text = input.getText();
        return text == null ? "" : text.toString();
    }

    /**
     * Returns the message of a field error.
     *
     * @param context the context for strings
     * @param error the error
     * @param price true for a price field, false for liters
     * @return the text to show under the field
     */
    @NonNull
    protected static String errorText(@NonNull Context context, @NonNull FieldError error,
            boolean price) {
        Objects.requireNonNull(context, "context");
        @StringRes int res;
        switch (error) {
            case EMPTY:
                res = price ? R.string.catalog_error_price_empty : R.string.catalog_error_number_empty;
                break;
            case TOO_MANY_DECIMALS:
                res = R.string.catalog_error_decimals;
                break;
            case NOT_POSITIVE:
                res = R.string.catalog_error_not_positive;
                break;
            case TOO_LONG:
                return context.getString(R.string.catalog_error_name_too_long,
                        CatalogValidator.MAX_NAME_LENGTH);
            case INVALID_NUMBER:
            default:
                res = price ? R.string.catalog_error_price_invalid : R.string.catalog_error_number_invalid;
                break;
        }
        return context.getString(res);
    }

    /**
     * Returns the message of a name field error.
     *
     * @param context the context for strings
     * @param error the error
     * @return the text to show under the name field
     */
    @NonNull
    protected static String nameErrorText(@NonNull Context context, @NonNull FieldError error) {
        return error == FieldError.TOO_LONG
                ? context.getString(R.string.catalog_error_name_too_long,
                        CatalogValidator.MAX_NAME_LENGTH)
                : context.getString(R.string.catalog_error_name_empty);
    }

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
}
