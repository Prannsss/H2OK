package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * When to ask for the notification permission (spec decision D8): once per phone, only where
 * Android asks at runtime (Android 13 and later), and never again after the person answered, so a
 * denial is never nagged about. Pure Java.
 */
public final class PermissionPromptPolicy {

    private final NotificationPermissionPrefs prefs;
    private final boolean runtimePermissionNeeded;
    private final BooleanSupplier granted;

    /**
     * Creates the policy.
     *
     * @param prefs the per-phone flag, required
     * @param runtimePermissionNeeded true on Android 13 and later
     * @param granted tells whether the permission is already granted, required
     */
    public PermissionPromptPolicy(@NonNull NotificationPermissionPrefs prefs, boolean runtimePermissionNeeded,
            @NonNull BooleanSupplier granted) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.runtimePermissionNeeded = runtimePermissionNeeded;
        this.granted = Objects.requireNonNull(granted, "granted");
    }

    /**
     * Tells whether the rationale card should be on screen.
     *
     * @return true when permission is needed, not granted and the card was never answered
     */
    public boolean shouldShowCard() {
        return runtimePermissionNeeded && !granted.getAsBoolean() && !prefs.wasPrompted();
    }

    /**
     * Handles "Turn on". The card is answered for good, whatever the system dialog result is.
     *
     * @return true when the system permission dialog should open now
     */
    public boolean onTurnOn() {
        boolean ask = runtimePermissionNeeded && !granted.getAsBoolean();
        prefs.markPrompted();
        return ask;
    }

    /** Handles "Not now": the card is answered for good. */
    public void onNotNow() {
        prefs.markPrompted();
    }
}
