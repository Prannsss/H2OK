package com.h2ok.prannsss.app.data.net;

import androidx.annotation.NonNull;

/**
 * Tells whether the device can reach the internet. Firestore writes made while offline never
 * complete, so ViewModels check this before starting a user-initiated write.
 */
public interface NetworkStatus {

    /** Receives a call each time the device goes online or offline. */
    @FunctionalInterface
    interface OnlineListener {

        /**
         * Called on the main thread when connectivity changes.
         *
         * @param online true when a validated internet connection is now available
         */
        void onOnlineChanged(boolean online);
    }

    /**
     * Returns whether a validated internet connection is available right now.
     *
     * @return true when online
     */
    boolean isOnline();

    /**
     * Starts telling the listener about connectivity changes. It is not called for the current
     * state; read {@link #isOnline()} for that. Adding the same listener twice has no effect.
     *
     * @param listener the listener, required
     */
    void addOnlineListener(@NonNull OnlineListener listener);

    /**
     * Stops telling the listener about changes. Removing a listener that was never added has no
     * effect.
     *
     * @param listener the listener, required
     */
    void removeOnlineListener(@NonNull OnlineListener listener);
}
