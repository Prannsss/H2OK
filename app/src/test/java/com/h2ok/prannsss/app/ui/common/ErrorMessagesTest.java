package com.h2ok.prannsss.app.ui.common;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;

import org.junit.Test;

public class ErrorMessagesTest {

    @Test
    public void networkNeedsInternet() {
        assertEquals(R.string.error_needs_internet,
                ErrorMessages.messageFor(AppError.of(AppError.Kind.NETWORK, "x")));
    }

    @Test
    public void everythingElseIsGeneric() {
        for (AppError.Kind kind : AppError.Kind.values()) {
            if (kind != AppError.Kind.NETWORK) {
                assertEquals(kind.name(), R.string.error_generic, ErrorMessages.messageFor(kind));
            }
        }
    }

    @Test
    public void signInMapsMissingGoogleAccount() {
        assertEquals(R.string.auth_error_no_google_account,
                ErrorMessages.signInMessageFor(AppError.of(AppError.Kind.NOT_FOUND, "x")));
        assertEquals(R.string.error_needs_internet,
                ErrorMessages.signInMessageFor(AppError.of(AppError.Kind.NETWORK, "x")));
    }
}
