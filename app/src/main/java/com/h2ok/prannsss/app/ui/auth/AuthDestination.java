package com.h2ok.prannsss.app.ui.auth;

/** Where the user should be after the auth gate decides. */
public enum AuthDestination {
    /** The first-run intro carousel (inside {@link AuthActivity}). */
    INTRO,
    /** The sign-in screen (inside {@link AuthActivity}). */
    SIGN_IN,
    /** Buyer onboarding (inside {@link AuthActivity}). */
    ONBOARDING,
    /** The buyer shell. */
    BUYER_HOME,
    /** The owner shell. */
    OWNER_HOME
}
