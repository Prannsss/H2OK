package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.util.Objects;

/** Pure validation rules for the two onboarding steps. */
public final class OnboardingValidator {

    private OnboardingValidator() {
    }

    /**
     * Validates step 1.
     *
     * @param fullName the typed name
     * @param mobile the typed mobile number
     * @return the problems found, empty when valid
     */
    @NonNull
    public static OnboardingErrors validateAbout(@NonNull String fullName, @NonNull String mobile) {
        Objects.requireNonNull(fullName, "fullName");
        Objects.requireNonNull(mobile, "mobile");
        OnboardingErrors errors = OnboardingErrors.none();
        if (fullName.trim().isEmpty()) {
            errors = errors.with(OnboardingErrors.Field.NAME, OnboardingErrors.Problem.REQUIRED);
        }
        if (mobile.trim().isEmpty()) {
            errors = errors.with(OnboardingErrors.Field.MOBILE, OnboardingErrors.Problem.REQUIRED);
        } else if (!PhoneNumber.isValid(mobile)) {
            errors = errors.with(OnboardingErrors.Field.MOBILE, OnboardingErrors.Problem.INVALID);
        }
        return errors;
    }

    /**
     * Validates step 2 (address, consent).
     *
     * @param line the address line
     * @param barangay the barangay
     * @param city the city
     * @param consent whether the privacy box is ticked
     * @return the problems found, empty when valid
     */
    @NonNull
    public static OnboardingErrors validateAddress(@NonNull String line, @NonNull String barangay,
            @NonNull String city, boolean consent) {
        Objects.requireNonNull(line, "line");
        Objects.requireNonNull(barangay, "barangay");
        Objects.requireNonNull(city, "city");
        OnboardingErrors errors = OnboardingErrors.none();
        if (line.trim().isEmpty()) {
            errors = errors.with(OnboardingErrors.Field.LINE, OnboardingErrors.Problem.REQUIRED);
        }
        if (barangay.trim().isEmpty()) {
            errors = errors.with(OnboardingErrors.Field.BARANGAY, OnboardingErrors.Problem.REQUIRED);
        }
        if (city.trim().isEmpty()) {
            errors = errors.with(OnboardingErrors.Field.CITY, OnboardingErrors.Problem.REQUIRED);
        }
        if (!consent) {
            errors = errors.with(OnboardingErrors.Field.CONSENT, OnboardingErrors.Problem.REQUIRED);
        }
        return errors;
    }
}
