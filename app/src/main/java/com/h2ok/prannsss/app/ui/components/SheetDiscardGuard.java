package com.h2ok.prannsss.app.ui.components;

import android.app.Dialog;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.Objects;

/**
 * Asks "Discard your changes?" before an edit sheet with unsaved changes closes by the back key,
 * a tap outside, a swipe down or its Cancel button. A sheet without changes closes at once.
 */
public final class SheetDiscardGuard {

    /** Tells whether the sheet holds unsaved changes. */
    @FunctionalInterface
    public interface DirtySource {
        /**
         * Tells whether the sheet holds unsaved changes.
         *
         * @return true when something was edited and not saved
         */
        boolean isDirty();
    }

    private final BottomSheetDialogFragment sheet;
    private final DirtySource source;
    private BottomSheetBehavior<?> behavior;

    private SheetDiscardGuard(BottomSheetDialogFragment sheet, DirtySource source) {
        this.sheet = sheet;
        this.source = source;
    }

    /**
     * Installs the guard on a sheet whose dialog already exists (call from onViewCreated).
     *
     * @param sheet the sheet
     * @param source tells whether the sheet is dirty
     * @return the guard; call {@link #requestClose()} from the Cancel button
     */
    @NonNull
    public static SheetDiscardGuard attach(@NonNull BottomSheetDialogFragment sheet,
            @NonNull DirtySource source) {
        SheetDiscardGuard guard = new SheetDiscardGuard(
                Objects.requireNonNull(sheet, "sheet"), Objects.requireNonNull(source, "source"));
        guard.install();
        return guard;
    }

    /** Closes the sheet, asking first when it holds unsaved changes. */
    public void requestClose() {
        if (source.isDirty()) {
            ConfirmDialog.confirmDiscard(sheet.requireContext(), sheet::dismiss);
        } else {
            sheet.dismiss();
        }
    }

    /**
     * Lets the sheet be swiped away while it is clean and holds it in place once it is dirty.
     * Call it after every change of the form.
     */
    public void refresh() {
        if (behavior != null) {
            behavior.setHideable(!source.isDirty());
        }
    }

    private void install() {
        Dialog dialog = sheet.getDialog();
        if (!(dialog instanceof BottomSheetDialog)) {
            return;
        }
        BottomSheetDialog bottomSheet = (BottomSheetDialog) dialog;
        bottomSheet.getOnBackPressedDispatcher().addCallback(sheet,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        requestClose();
                    }
                });
        // The guard decides what a tap outside does; a clean sheet may still be swiped away,
        // a dirty one is held in place and asks.
        bottomSheet.setCancelable(true);
        View outside = bottomSheet.findViewById(com.google.android.material.R.id.touch_outside);
        if (outside != null) {
            outside.setOnClickListener(v -> requestClose());
        }
        behavior = bottomSheet.getBehavior();
        refresh();
        BottomSheetBehavior<?> sheetBehavior = behavior;
        behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View sheetView, int newState) {
                if (newState == BottomSheetBehavior.STATE_DRAGGING) {
                    refresh();
                } else if (newState == BottomSheetBehavior.STATE_COLLAPSED
                        || newState == BottomSheetBehavior.STATE_HALF_EXPANDED) {
                    sheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                    requestClose();
                }
            }

            @Override
            public void onSlide(@NonNull View sheetView, float slideOffset) {
                // Only the settled states matter.
            }
        });
    }
}
