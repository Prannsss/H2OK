package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;

/** Maps counter outcomes and payment methods to the strings the owner reads. */
public final class CounterTexts {

    private CounterTexts() {
    }

    /**
     * Returns the note for a one-shot counter message.
     *
     * @param message the message
     * @return a string resource id
     */
    @StringRes
    public static int counterMessage(@NonNull CounterMessage message) {
        switch (Objects.requireNonNull(message, "message")) {
            case ITEMS_NO_LONGER_OFFERED:
                return R.string.counter_message_items_removed;
            case CART_FULL:
                return R.string.counter_message_cart_full;
            default:
                throw new IllegalArgumentException("Unknown message " + message);
        }
    }

    /**
     * Returns the explanation for a sale that was not saved.
     *
     * @param message why the sale failed
     * @return a string resource id
     */
    @StringRes
    public static int saleMessage(@NonNull SaleMessage message) {
        switch (Objects.requireNonNull(message, "message")) {
            case EMPTY_CART:
                return R.string.counter_sale_error_empty;
            case NOT_OFFERED:
                return R.string.counter_sale_error_not_offered;
            case NOT_ENOUGH_CASH:
                return R.string.counter_sale_error_cash;
            case CREDIT_OFF:
                return R.string.counter_sale_error_credit_off;
            case OVER_LIMIT:
                return R.string.counter_sale_error_over_limit;
            case BORROW_NEEDS_CUSTOMER:
                return R.string.counter_sale_error_borrow_customer;
            case BORROW_TOO_MANY:
                return R.string.counter_sale_error_borrow_many;
            case SAVE_FAILED:
                return R.string.counter_sale_error_save;
            default:
                throw new IllegalArgumentException("Unknown message " + message);
        }
    }

    /**
     * Returns the text of a payment method button.
     *
     * @param method the method
     * @return a string resource id
     */
    @StringRes
    public static int methodLabel(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case CASH:
                return R.string.counter_pay_cash;
            case GCASH:
                return R.string.counter_pay_gcash;
            case MAYA:
                return R.string.counter_pay_maya;
            case UTANG:
                return R.string.counter_pay_utang;
            default:
                throw new IllegalArgumentException("Unknown method " + method);
        }
    }

    /**
     * Returns the text of an error on the new-customer form.
     *
     * @param error the error
     * @return a string resource id
     */
    @StringRes
    public static int customerError(@NonNull CustomerInputError error) {
        switch (Objects.requireNonNull(error, "error")) {
            case NAME_REQUIRED:
                return R.string.counter_new_error_name_required;
            case NAME_TOO_LONG:
                return R.string.counter_new_error_name_long;
            case MOBILE_INVALID:
                return R.string.counter_new_error_mobile;
            case LIMIT_INVALID:
                return R.string.counter_new_error_limit;
            default:
                throw new IllegalArgumentException("Unknown error " + error);
        }
    }
}
