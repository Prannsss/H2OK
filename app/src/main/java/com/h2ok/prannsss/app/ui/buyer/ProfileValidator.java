package com.h2ok.prannsss.app.ui.buyer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.validation.ProfileRules;

/** Maps the shared {@link ProfileRules} results to the errors the Profile screen shows. */
public final class ProfileValidator {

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
        ProfileRules.Problem problem = ProfileRules.checkName(name);
        if (problem == null) {
            return null;
        }
        return problem == ProfileRules.Problem.TOO_LONG
                ? ProfileFieldError.NAME_TOO_LONG : ProfileFieldError.NAME_EMPTY;
    }

    /**
     * Checks a mobile number.
     *
     * @param mobile the typed number, not null
     * @return the problem, or null when the number is acceptable
     */
    @Nullable
    public static ProfileFieldError checkMobile(@NonNull String mobile) {
        ProfileRules.Problem problem = ProfileRules.checkMobile(mobile);
        if (problem == null) {
            return null;
        }
        return problem == ProfileRules.Problem.REQUIRED
                ? ProfileFieldError.MOBILE_REQUIRED : ProfileFieldError.MOBILE_INVALID;
    }
}
