package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.util.Objects;

/** Maps sales enums to the text shown for them. */
public final class SalesTexts {

    private SalesTexts() {
    }

    /**
     * Returns the plain name of a payment method.
     *
     * @param method the method
     * @return a string resource id
     */
    @StringRes
    public static int method(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case CASH:
                return R.string.sales_method_cash;
            case GCASH:
                return R.string.sales_method_gcash;
            case MAYA:
                return R.string.sales_method_maya;
            case UTANG:
                return R.string.sales_method_utang;
            default:
                throw new IllegalArgumentException("Unknown method " + method);
        }
    }

    /**
     * Returns the name of a payment method, with "(demo)" for the e-wallets.
     *
     * @param method the method
     * @return a string resource id
     */
    @StringRes
    public static int methodWithDemo(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case GCASH:
                return R.string.sales_method_gcash_demo;
            case MAYA:
                return R.string.sales_method_maya_demo;
            default:
                return method(method);
        }
    }

    /**
     * Returns the name of a void reason.
     *
     * @param reason the reason
     * @return a string resource id
     */
    @StringRes
    public static int voidReason(@NonNull VoidReason reason) {
        switch (Objects.requireNonNull(reason, "reason")) {
            case WRONG_ITEM:
                return R.string.sales_void_reason_wrong_item;
            case WRONG_AMOUNT:
                return R.string.sales_void_reason_wrong_amount;
            case CUSTOMER_RETURNED:
                return R.string.sales_void_reason_customer_returned;
            case OTHER:
                return R.string.sales_void_reason_other;
            default:
                throw new IllegalArgumentException("Unknown reason " + reason);
        }
    }

    /**
     * Returns the text of a sales message.
     *
     * @param message the message
     * @return a string resource id
     */
    @StringRes
    public static int message(@NonNull SalesMessage message) {
        switch (Objects.requireNonNull(message, "message")) {
            case SALE_VOIDED:
                return R.string.sales_message_voided;
            case VOID_FAILED:
                return R.string.sales_message_void_failed;
            default:
                throw new IllegalArgumentException("Unknown message " + message);
        }
    }
}
