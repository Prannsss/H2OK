package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/**
 * The in-app notification switches (master, one per {@link NotificationType} and one per {@link EmailType}), all on by default.
 * Off means nothing of that kind is posted and its background work is not scheduled; the in-app
 * inbox and badges are not affected.
 */
public interface NotificationPrefs {

    /**
     * Returns the current switches.
     *
     * @return the settings
     */
    @NonNull
    NotificationSettings getSettings();

    /**
     * Turns every notification on or off and remembers the choice. The per-kind switches keep their state.
     *
     * @param enabled the new master state
     */
    void setMasterEnabled(boolean enabled);

    /**
     * Turns one kind on or off and remembers the choice.
     *
     * @param type the kind, required
     * @param enabled the new state
     */
    void setTypeEnabled(@NonNull NotificationType type, boolean enabled);

    /**
     * Turns one email on or off and remembers the choice. Emails are sent by the push worker, so
     * the choice reaches it through the mirror on the user's profile.
     *
     * @param type the email, required
     * @param enabled the new state
     */
    void setEmailEnabled(@NonNull EmailType type, boolean enabled);

    /**
     * Observes the switches.
     *
     * @return a LiveData that always holds the current settings
     */
    @NonNull
    LiveData<NotificationSettings> observe();

    /**
     * Tells whether a kind may be posted and scheduled right now.
     *
     * @param type the kind, required
     * @return true when the master switch and the kind's switch are both on
     */
    default boolean isAllowed(@NonNull NotificationType type) {
        return getSettings().isAllowed(type);
    }
}
