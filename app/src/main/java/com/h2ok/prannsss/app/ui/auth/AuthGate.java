package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.util.Objects;

/** Pure routing rules: decides the first screen for a signed-out or signed-in user. */
public final class AuthGate {

    private AuthGate() {
    }

    /**
     * Routes a signed-out user.
     *
     * @param introSeen whether the intro carousel was already shown on this device
     * @return sign-in after the first run, otherwise the intro
     */
    @NonNull
    public static AuthDestination forSignedOut(boolean introSeen) {
        return introSeen ? AuthDestination.SIGN_IN : AuthDestination.INTRO;
    }

    /**
     * Routes a signed-in user by role and onboarding state.
     *
     * @param profile the stored profile, not null
     * @return owner home, onboarding for an unfinished buyer, otherwise buyer home
     */
    @NonNull
    public static AuthDestination forProfile(@NonNull UserProfile profile) {
        Objects.requireNonNull(profile, "profile");
        if (profile.isOwner()) {
            return AuthDestination.OWNER_HOME;
        }
        return profile.isOnboardingComplete()
                ? AuthDestination.BUYER_HOME : AuthDestination.ONBOARDING;
    }
}
