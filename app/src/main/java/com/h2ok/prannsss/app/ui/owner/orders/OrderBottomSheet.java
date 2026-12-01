package com.h2ok.prannsss.app.ui.owner.orders;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.ui.components.SheetDiscardGuard;

/**
 * Shared setup of the owner's order sheets: keyboard resizing, an expanded start, the discard guard
 * and handing the outcome to the screen that opened the sheet.
 */
abstract class OrderBottomSheet extends BottomSheetDialogFragment {

    @Nullable
    private SheetDiscardGuard discardGuard;

    /**
     * Makes the sheet ask "Discard your changes?" before it closes with unsaved changes. Call it
     * once from onViewCreated.
     *
     * @param source tells whether the sheet holds something the owner entered
     */
    void guardUnsavedChanges(@NonNull SheetDiscardGuard.DirtySource source) {
        discardGuard = SheetDiscardGuard.attach(this, source);
    }

    /** Re-checks whether the sheet may be swiped away; call after every change of the form. */
    void refreshGuard() {
        if (discardGuard != null) {
            discardGuard.refresh();
        }
    }

    /** Closes the sheet, asking first when it holds unsaved changes. For the Cancel button. */
    void closeAskingIfDirty() {
        if (discardGuard != null) {
            discardGuard.requestClose();
        } else {
            dismiss();
        }
    }

    /**
     * Handles the outcome of the sheet's action: a success and a stale order close the sheet and
     * tell the screen behind it; any other problem shows a Snackbar and keeps the sheet open.
     *
     * @param notice what happened
     * @param anchor a view inside the sheet to attach the Snackbar to
     */
    void deliver(@NonNull OrderNotice notice, @NonNull View anchor) {
        boolean finished = !notice.isError() || notice.getKind() == OrderNotice.Kind.STALE;
        if (!finished) {
            Snackbar.make(anchor, OwnerOrderTexts.notice(requireContext(), notice),
                    Snackbar.LENGTH_LONG).show();
            return;
        }
        Fragment parent = getParentFragment();
        if (parent instanceof OrderNoticeHost) {
            ((OrderNoticeHost) parent).showNotice(notice);
        }
        dismissAllowingStateLoss();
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
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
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
