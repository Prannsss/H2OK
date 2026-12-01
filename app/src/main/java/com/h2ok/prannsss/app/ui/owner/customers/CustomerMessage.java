package com.h2ok.prannsss.app.ui.owner.customers;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.customer.CustomerChangeException;

import java.util.Objects;

/** The short messages of the customer screens, for a Snackbar or a sheet. */
public enum CustomerMessage {
    /** A write needs the internet. */
    NEEDS_INTERNET,
    /** A save failed for another reason. */
    SAVE_FAILED,
    /** The customer record changed or is missing. */
    NOT_FOUND,
    /** The customer was added. */
    CUSTOMER_ADDED,
    /** The details were saved. */
    DETAILS_SAVED,
    /** A payment was recorded. */
    PAYMENT_SAVED,
    /** An adjustment was recorded. */
    ADJUSTMENT_SAVED,
    /** Gallons were lent. */
    GALLONS_LENT,
    /** Gallons were taken back. */
    GALLONS_RETURNED,
    /** The utang was closed. */
    UTANG_CLOSED,
    /** The records were linked. */
    LINKED,
    /** The default limit was saved. */
    DEFAULT_LIMIT_SAVED,
    /** The amount is missing or zero. */
    AMOUNT_NOT_POSITIVE,
    /** The adjustment is zero. */
    AMOUNT_ZERO,
    /** Nothing is owed. */
    NOTHING_OWED,
    /** The payment is more than what is owed. */
    OVER_BALANCE,
    /** The adjustment would lower the balance below zero. */
    BELOW_ZERO,
    /** No reason was chosen. */
    REASON_REQUIRED,
    /** The reason Other needs a note. */
    NOTE_REQUIRED,
    /** The note is too long. */
    NOTE_TOO_LONG,
    /** The number of gallons is below one. */
    QTY_NOT_POSITIVE,
    /** More gallons than the customer holds. */
    MORE_THAN_HELD,
    /** Utang can only be closed at zero. */
    BALANCE_NOT_ZERO,
    /** The utang is already closed. */
    ALREADY_CLOSED,
    /** The two records are not the same person. */
    NOT_A_MATCH,
    /** A record is already linked. */
    ALREADY_LINKED,
    /** The action needs a customer. */
    CUSTOMER_REQUIRED,
    /** The station settings are not loaded yet. */
    STATION_UNAVAILABLE;

    /**
     * Maps a broken domain rule to its message.
     *
     * @param problem the rule, required
     * @return the message
     */
    @NonNull
    public static CustomerMessage of(@NonNull CustomerChangeException.Problem problem) {
        switch (Objects.requireNonNull(problem, "problem")) {
            case AMOUNT_NOT_POSITIVE:
                return AMOUNT_NOT_POSITIVE;
            case AMOUNT_ZERO:
                return AMOUNT_ZERO;
            case NOTHING_OWED:
                return NOTHING_OWED;
            case OVER_BALANCE:
                return OVER_BALANCE;
            case BELOW_ZERO:
                return BELOW_ZERO;
            case NOTE_REQUIRED:
                return NOTE_REQUIRED;
            case NOTE_TOO_LONG:
                return NOTE_TOO_LONG;
            case QTY_NOT_POSITIVE:
                return QTY_NOT_POSITIVE;
            case MORE_THAN_HELD:
                return MORE_THAN_HELD;
            case BALANCE_NOT_ZERO:
                return BALANCE_NOT_ZERO;
            case ALREADY_CLOSED:
                return ALREADY_CLOSED;
            case NOT_A_MATCH:
                return NOT_A_MATCH;
            case ALREADY_LINKED:
                return ALREADY_LINKED;
            case CUSTOMER_REQUIRED:
            default:
                return CUSTOMER_REQUIRED;
        }
    }

    /**
     * Maps a failed save to its message.
     *
     * @param error the failure, required
     * @return the message
     */
    @NonNull
    public static CustomerMessage of(@NonNull AppError error) {
        switch (Objects.requireNonNull(error, "error").getKind()) {
            case NETWORK:
                return NEEDS_INTERNET;
            case NOT_FOUND:
                return NOT_FOUND;
            default:
                return SAVE_FAILED;
        }
    }
}
