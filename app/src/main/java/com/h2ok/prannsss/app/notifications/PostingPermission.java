package com.h2ok.prannsss.app.notifications;

/** Tells whether the app may post system notifications right now. */
@FunctionalInterface
public interface PostingPermission {

    /**
     * Checks the permission (Android 13 and later) and the user's notification settings.
     *
     * @return true when a notification would be shown
     */
    boolean canPost();
}
