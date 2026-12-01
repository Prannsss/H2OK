package com.h2ok.prannsss.app.domain.validation;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.util.Objects;

/**
 * The one set of rules for a person's name, mobile number and address lines. Pure Java, so
 * onboarding, the profile screen and the address form all agree.
 */
public final class ProfileRules {

    /** Longest accepted full name, after trimming. */
    public static final int MAX_NAME_LENGTH = 60;

    /** Why a value was rejected. */
    public enum Problem {
        /** The value is blank. */
        REQUIRED,
        /** The value is longer than allowed. */
        TOO_LONG,
        /** The value is not in an accepted format. */
        INVALID
    }

    private ProfileRules() {
    }

    /**
     * Checks a full name.
     *
     * @param name the typed name, not null
     * @return the problem, or null when the name is acceptable
     */
    @Nullable
    public static Problem checkName(@NonNull String name) {
        String trimmed = Objects.requireNonNull(name, "name").trim();
        if (trimmed.isEmpty()) {
            return Problem.REQUIRED;
        }
        return trimmed.length() > MAX_NAME_LENGTH ? Problem.TOO_LONG : null;
    }

    /**
     * Checks a Philippine mobile number.
     *
     * @param mobile the typed number, not null
     * @return REQUIRED when blank, INVALID when not a mobile number, otherwise null
     */
    @Nullable
    public static Problem checkMobile(@NonNull String mobile) {
        String trimmed = Objects.requireNonNull(mobile, "mobile").trim();
        if (trimmed.isEmpty()) {
            return Problem.REQUIRED;
        }
        return PhoneNumber.parseFlexible(trimmed) != null ? null : Problem.INVALID;
    }

    /**
     * Checks a field that only has to be filled in, such as an address line.
     *
     * @param value the typed text, not null
     * @return REQUIRED when blank, otherwise null
     */
    @Nullable
    public static Problem checkRequired(@NonNull String value) {
        return Objects.requireNonNull(value, "value").trim().isEmpty() ? Problem.REQUIRED : null;
    }
}
