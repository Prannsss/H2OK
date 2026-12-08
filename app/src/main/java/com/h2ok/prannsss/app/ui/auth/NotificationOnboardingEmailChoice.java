package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationPrefsMirrorSync;

import java.util.Objects;

import javax.inject.Inject;

/** {@link OnboardingEmailChoice} backed by the notification switches and their profile mirror. */
public final class NotificationOnboardingEmailChoice implements OnboardingEmailChoice {

    private final NotificationPrefs prefs;
    private final NotificationPrefsMirrorSync mirror;

    /**
     * Creates the saver.
     *
     * @param prefs the notification switches, required
     * @param mirror copies the switches to the profile, required
     */
    @Inject
    public NotificationOnboardingEmailChoice(@NonNull NotificationPrefs prefs,
            @NonNull NotificationPrefsMirrorSync mirror) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.mirror = Objects.requireNonNull(mirror, "mirror");
    }

    @Override
    public void save(boolean enabled) {
        for (EmailType type : EmailType.values()) {
            prefs.setEmailEnabled(type, enabled);
        }
    }

    @Override
    public void sync() {
        mirror.refresh();
    }
}
