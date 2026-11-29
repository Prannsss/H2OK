package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.validation.ProfileRules;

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
        errors = withProblem(errors, OnboardingErrors.Field.NAME, ProfileRules.checkName(fullName));
        errors = withProblem(errors, OnboardingErrors.Field.MOBILE,
                ProfileRules.checkMobile(mobile));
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
        errors = withProblem(errors, OnboardingErrors.Field.LINE, ProfileRules.checkRequired(line));
        errors = withProblem(errors, OnboardingErrors.Field.BARANGAY,
                ProfileRules.checkRequired(barangay));
        errors = withProblem(errors, OnboardingErrors.Field.CITY, ProfileRules.checkRequired(city));
        if (!consent) {
            errors = errors.with(OnboardingErrors.Field.CONSENT, OnboardingErrors.Problem.REQUIRED);
        }
        return errors;
    }

    private static OnboardingErrors withProblem(OnboardingErrors errors,
            OnboardingErrors.Field field, @Nullable ProfileRules.Problem problem) {
        if (problem == null) {
            return errors;
        }
        switch (problem) {
            case REQUIRED:
                return errors.with(field, OnboardingErrors.Problem.REQUIRED);
            case TOO_LONG:
                return errors.with(field, OnboardingErrors.Problem.TOO_LONG);
            case INVALID:
            default:
                return errors.with(field, OnboardingErrors.Problem.INVALID);
        }
    }
}
