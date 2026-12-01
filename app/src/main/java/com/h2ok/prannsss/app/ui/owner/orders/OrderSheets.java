package com.h2ok.prannsss.app.ui.owner.orders;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import java.util.Objects;

/** Opens the owner's order sheets. */
public final class OrderSheets {

    private OrderSheets() {
    }

    /**
     * Shows a sheet unless one is already showing.
     *
     * @param manager the fragment manager of the screen that opens the sheet, required
     * @param kind which sheet, required
     * @param orderId the order the sheet works on, required
     */
    public static void show(@NonNull FragmentManager manager, @NonNull OrderSheetKind kind,
            @NonNull String orderId) {
        Objects.requireNonNull(manager, "manager");
        String tag = "OwnerOrderSheet";
        if (manager.findFragmentByTag(tag) != null) {
            return;
        }
        DialogFragment sheet = create(Objects.requireNonNull(kind, "kind"));
        Bundle args = new Bundle();
        args.putString(OrderFormViewModel.ARG_ORDER_ID, Objects.requireNonNull(orderId, "orderId"));
        args.putBoolean(RiderNoteSheet.ARG_BEFORE_SENDING_OUT, kind == OrderSheetKind.DISPATCH_NOTE);
        sheet.setArguments(args);
        sheet.show(manager, tag);
    }

    private static DialogFragment create(OrderSheetKind kind) {
        switch (kind) {
            case DECLINE:
                return new DeclineSheet();
            case COMPLETE:
                return new CompleteSheet();
            case VOID:
                return new OrderVoidSheet();
            case RIDER_NOTE:
            case DISPATCH_NOTE:
            default:
                return new RiderNoteSheet();
        }
    }
}
