package com.h2ok.prannsss.app.data.net;

/**
 * Tells whether the device can reach the internet. Firestore writes made while offline never
 * complete, so ViewModels check this before starting a user-initiated write.
 */
public interface NetworkStatus {

    /**
     * Returns whether a validated internet connection is available right now.
     *
     * @return true when online
     */
    boolean isOnline();
}
