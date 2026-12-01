package com.h2ok.prannsss.app.ui.owner.customers;

import android.app.Dialog;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.textfield.TextInputEditText;
import com.h2ok.prannsss.app.ui.components.SheetDiscardGuard;

/** Shared setup of the customer bottom sheets: keyboard resizing, an expanded start and the discard guard. */
abstract class BaseCustomerSheet extends BottomSheetDialogFragment {

    @Nullable
    private SheetDiscardGuard discardGuard;

    /**
     * Makes the sheet ask "Discard your changes?" before it closes with unsaved changes. Call it
     * once from onViewCreated.
     *
     * @param source tells whether the fields differ from what they started with
     */
    void guardUnsavedChanges(@NonNull SheetDiscardGuard.DirtySource source) {
        discardGuard = SheetDiscardGuard.attach(this, source);
    }

    /** Closes the sheet, asking first when it holds unsaved changes. For the Cancel button. */
    void closeAskingIfDirty() {
        if (discardGuard != null) {
            discardGuard.requestClose();
        } else {
            dismiss();
        }
    }

    /** Lets the guard re-read whether the sheet may be swiped away. Call after every field change. */
    void refreshGuard() {
        if (discardGuard != null) {
            discardGuard.refresh();
        }
    }

    @Override
    public void onDestroyView() {
        discardGuard = null;
        super.onDestroyView();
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

    /**
     * Reads what was typed in an input.
     *
     * @param input the input
     * @return the text, empty when nothing was typed
     */
    @NonNull
    static String textOf(@NonNull TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
