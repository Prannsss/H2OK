package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;

/** The step that runs before an account signs out: it removes this phone's push registration. */
@FunctionalInterface
public interface PushSignOutStep {

    /**
     * Removes the push registration and the local push token, then runs {@code proceed}, which signs
     * out. {@code proceed} must run exactly once, even when this phone is offline.
     *
     * @param proceed the sign-out, required
     */
    @MainThread
    void beforeSignOut(@NonNull Runnable proceed);
}
