package com.h2ok.prannsss.app.ui.buyer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.util.Objects;

/** Checks profile field input. Pure Java so it is easy to test. */
public final class ProfileValidator {

    /** Longest accepted full name. */
    public static final int MAX_NAME_LENGTH = 60;

    private ProfileValidator() {
    }

    /**
     * Checks a full name.
     *
     * @param name the typed name, not null
     * @return the problem, or null when the name is acceptable
     */
    @Nullable
    public static ProfileFieldError checkName(@NonNull String name) {
        Objects.requireNonNull(name, "name");
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            return ProfileFieldError.NAME_EMPTY;
        }
        if (trimmed.length() > MAX_NAME_LENGTH) {
            return ProfileFieldError.NAME_TOO_LONG;
        }
        return null;
    }

    /**
     * Checks a mobile number.
     *
     * @param mobile the typed number, not null
     * @return the problem, or null when the number is acceptable
     */
    @Nullable
    public static ProfileFieldError checkMobile(@NonNull String mobile) {
        Objects.requireNonNull(mobile, "mobile");
        return PhoneNumber.isValid(mobile) ? null : ProfileFieldError.MOBILE_INVALID;
    }
}
