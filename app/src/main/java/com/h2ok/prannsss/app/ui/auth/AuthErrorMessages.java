package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;

import java.util.Objects;

/** Maps an {@link AppError} to the user-facing message for the auth screens. */
public final class AuthErrorMessages {

    private AuthErrorMessages() {
    }

    /**
     * Picks the message for a failure.
     *
     * @param error the error, not null
     * @return a string resource id
     */
    @StringRes
    public static int messageFor(@NonNull AppError error) {
        switch (Objects.requireNonNull(error, "error").getKind()) {
            case NETWORK:
                return R.string.error_needs_internet;
            case NOT_FOUND:
                return R.string.auth_error_no_google_account;
            default:
                return R.string.error_generic;
        }
    }
}
