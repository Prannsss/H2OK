package com.h2ok.prannsss.app.ui.owner.expenses;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;

import java.util.Objects;

/** Words and icons of the Expenses screen, kept out of the view model so it stays testable. */
public final class ExpenseTexts {

    private ExpenseTexts() {
    }

    /**
     * Returns the name of a category.
     *
     * @param category the category, required
     * @return a string resource
     */
    @StringRes
    public static int category(@NonNull ExpenseCategory category) {
        switch (Objects.requireNonNull(category, "category")) {
            case STOCK_PURCHASES:
                return R.string.expense_category_stock_purchases;
            case ELECTRICITY:
                return R.string.expense_category_electricity;
            case WATER_SOURCE:
                return R.string.expense_category_water_source;
            case RENT:
                return R.string.expense_category_rent;
            case SALARIES:
                return R.string.expense_category_salaries;
            case FUEL_DELIVERY:
                return R.string.expense_category_fuel_delivery;
            case REPAIRS_MAINTENANCE:
                return R.string.expense_category_repairs_maintenance;
            case SUPPLIES:
                return R.string.expense_category_supplies;
            case OTHER:
            default:
                return R.string.expense_category_other;
        }
    }

    /**
     * Returns the icon of a category.
     *
     * @param category the category, required
     * @return a drawable resource
     */
    @DrawableRes
    public static int icon(@NonNull ExpenseCategory category) {
        switch (Objects.requireNonNull(category, "category")) {
            case STOCK_PURCHASES:
                return R.drawable.ic_storefront;
            case ELECTRICITY:
                return R.drawable.ic_bolt;
            case WATER_SOURCE:
                return R.drawable.ic_water_drop;
            case RENT:
                return R.drawable.ic_home;
            case SALARIES:
                return R.drawable.ic_person;
            case FUEL_DELIVERY:
                return R.drawable.ic_local_shipping;
            case REPAIRS_MAINTENANCE:
                return R.drawable.ic_build;
            case SUPPLIES:
                return R.drawable.ic_inventory;
            case OTHER:
            default:
                return R.drawable.ic_receipt;
        }
    }

    /**
     * Returns the words for a field problem.
     *
     * @param error the problem, required
     * @return a string resource
     */
    @StringRes
    public static int error(@NonNull ExpenseFormError error) {
        switch (Objects.requireNonNull(error, "error")) {
            case AMOUNT_REQUIRED:
                return R.string.expense_error_amount_required;
            case AMOUNT_TOO_LARGE:
                return R.string.expense_error_amount_too_large;
            case CATEGORY_REQUIRED:
                return R.string.expense_error_category_required;
            case NOTE_REQUIRED:
                return R.string.expense_error_note_required;
            case NOTE_TOO_LONG:
                return R.string.expense_error_note_too_long;
            case DATE_IN_FUTURE:
            default:
                return R.string.expense_error_date_in_future;
        }
    }

    /**
     * Returns the words for a one-shot result.
     *
     * @param message the result, required
     * @return a string resource
     */
    @StringRes
    public static int message(@NonNull ExpenseMessage message) {
        switch (Objects.requireNonNull(message, "message")) {
            case ADDED:
                return R.string.expense_message_added;
            case SAVED:
                return R.string.expense_message_saved;
            case DELETED:
                return R.string.expense_message_deleted;
            case AUTOMATIC:
                return R.string.expense_message_automatic;
            case NEEDS_INTERNET:
                return R.string.error_needs_internet;
            case NOT_FOUND:
                return R.string.expense_message_not_found;
            case FAILED:
            default:
                return R.string.error_generic;
        }
    }

    /**
     * Maps a failed write to a message.
     *
     * @param error what went wrong, required
     * @return the message to show
     */
    @NonNull
    public static ExpenseMessage of(@NonNull AppError error) {
        switch (Objects.requireNonNull(error, "error").getKind()) {
            case NETWORK:
                return ExpenseMessage.NEEDS_INTERNET;
            case NOT_FOUND:
                return ExpenseMessage.NOT_FOUND;
            default:
                return ExpenseMessage.FAILED;
        }
    }
}
