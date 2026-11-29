package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;

import java.util.Objects;

/** Maps an {@link AppError} to the message every screen shows for it. */
public final class ErrorMessages {

    private ErrorMessages() {
    }

    /**
     * Picks the message for a failure.
     *
     * @param error the error, not null
     * @return a string resource id
     */
    @StringRes
    public static int messageFor(@NonNull AppError error) {
        return messageFor(Objects.requireNonNull(error, "error").getKind());
    }

    /**
     * Picks the message for a kind of failure.
     *
     * @param kind the kind, not null
     * @return a string resource id
     */
    @StringRes
    public static int messageFor(@NonNull AppError.Kind kind) {
        if (Objects.requireNonNull(kind, "kind") == AppError.Kind.NETWORK) {
            return R.string.error_needs_internet;
        }
        return R.string.error_generic;
    }

    /**
     * Picks the message for a failure while signing in: like {@link #messageFor(AppError)}, and
     * NOT_FOUND means the phone has no Google account.
     *
     * @param error the error, not null
     * @return a string resource id
     */
    @StringRes
    public static int signInMessageFor(@NonNull AppError error) {
        if (Objects.requireNonNull(error, "error").getKind() == AppError.Kind.NOT_FOUND) {
            return R.string.auth_error_no_google_account;
        }
        return messageFor(error);
    }
}
