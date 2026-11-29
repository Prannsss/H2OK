package com.h2ok.prannsss.app.ui.owner.inventory;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.model.AdjustReason;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.StockMovementType;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;

import java.util.Objects;

/** Maps inventory enums to the text the screens show. */
public final class InventoryTexts {

    private InventoryTexts() {
    }

    /**
     * Picks the Snackbar text of a message.
     *
     * @param message the message, required
     * @return a string resource id
     */
    @StringRes
    public static int message(@NonNull InventoryMessage message) {
        switch (Objects.requireNonNull(message, "message")) {
            case STOCK_UPDATED:
                return R.string.inventory_message_stock_updated;
            case ITEM_ADDED:
                return R.string.inventory_message_item_added;
            case REORDER_SAVED:
                return R.string.inventory_message_reorder_saved;
            case ERROR_NEEDS_INTERNET:
                return ErrorMessages.messageFor(AppError.Kind.NETWORK);
            case ERROR_GENERIC:
            default:
                return ErrorMessages.messageFor(AppError.Kind.UNKNOWN);
        }
    }

    /**
     * Picks the text under a form field for an input error.
     *
     * @param error the error, required
     * @param unit the unit of the item the form is about, required
     * @return a string resource id
     */
    @StringRes
    public static int inputError(@NonNull InventoryInputError error, @NonNull QuantityUnit unit) {
        boolean pieces = Objects.requireNonNull(unit, "unit") == QuantityUnit.PIECES;
        switch (Objects.requireNonNull(error, "error")) {
            case NAME_EMPTY:
                return R.string.inventory_error_name_empty;
            case NAME_TOO_LONG:
                return R.string.inventory_error_name_too_long;
            case REORDER_INVALID:
                return pieces ? R.string.inventory_error_reorder_invalid_pieces
                        : R.string.inventory_error_reorder_invalid_liters;
            case QUANTITY_INVALID:
                return pieces ? R.string.inventory_error_quantity_invalid_pieces
                        : R.string.inventory_error_quantity_invalid_liters;
            case QUANTITY_NOT_POSITIVE:
                return R.string.inventory_error_quantity_not_positive;
            case DATE_MISSING:
                return R.string.inventory_error_date_missing;
            case DATE_IN_FUTURE:
                return R.string.inventory_error_date_in_future;
            case COST_INVALID:
                return R.string.inventory_error_cost_invalid;
            case REASON_REQUIRED:
                return R.string.inventory_error_reason_required;
            case NOTE_REQUIRED:
                return R.string.inventory_error_note_required;
            case NOTE_TOO_LONG:
            default:
                return R.string.inventory_error_note_too_long;
        }
    }

    /**
     * Picks the label of an adjustment reason.
     *
     * @param reason the reason, required
     * @return a string resource id
     */
    @StringRes
    public static int reason(@NonNull AdjustReason reason) {
        switch (Objects.requireNonNull(reason, "reason")) {
            case DAMAGED:
                return R.string.inventory_reason_damaged;
            case LOST:
                return R.string.inventory_reason_lost;
            case COUNT_CORRECTION:
                return R.string.inventory_reason_count_correction;
            case OTHER:
            default:
                return R.string.inventory_reason_other;
        }
    }

    /**
     * Picks the label of a movement type.
     *
     * @param type the type, required
     * @return a string resource id
     */
    @StringRes
    public static int movementType(@NonNull StockMovementType type) {
        switch (Objects.requireNonNull(type, "type")) {
            case IN:
                return R.string.inventory_movement_in;
            case ADJUST:
                return R.string.inventory_movement_adjust;
            case SALE:
                return R.string.inventory_movement_sale;
            case VOID_REVERSAL:
            default:
                return R.string.inventory_movement_void;
        }
    }

    /**
     * Describes how long ago a stock in was.
     *
     * @param context the context for strings
     * @param daysAgo calendar days, zero for today
     * @return for example {@code today}, {@code yesterday} or {@code 3 days ago}
     */
    @NonNull
    public static String age(@NonNull Context context, long daysAgo) {
        if (daysAgo == 0L) {
            return context.getString(R.string.inventory_age_today);
        }
        if (daysAgo == 1L) {
            return context.getString(R.string.inventory_age_yesterday);
        }
        int days = (int) Math.min(daysAgo, Integer.MAX_VALUE);
        return context.getResources().getQuantityString(R.plurals.inventory_age_days, days, days);
    }
}
