package com.h2ok.prannsss.app.ui.auth;

/** Saves the email choice made on the last onboarding step ("Stay in the loop"). */
public interface OnboardingEmailChoice {

    /**
     * Saves the choice on this phone, for both emails together.
     *
     * @param enabled true to get the "on the way" and "delivered" emails
     */
    void save(boolean enabled);

    /** Copies the saved choice to the profile, once the profile exists (after onboarding is saved). */
    void sync();
}
