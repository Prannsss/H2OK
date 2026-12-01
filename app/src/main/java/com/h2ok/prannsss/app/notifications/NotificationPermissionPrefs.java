package com.h2ok.prannsss.app.notifications;

/** Remembers on this phone whether the notification permission card was already answered. */
public interface NotificationPermissionPrefs {

    /**
     * Tells whether the person already tapped "Turn on" or "Not now".
     *
     * @return true when the card must not be shown again
     */
    boolean wasPrompted();

    /** Records that the card was answered; it is never shown again on this phone. */
    void markPrompted();
}
