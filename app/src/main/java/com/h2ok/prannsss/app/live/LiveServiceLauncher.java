package com.h2ok.prannsss.app.live;

/** Starts and stops the "Station is live" service. The Android details stay behind this interface. */
public interface LiveServiceLauncher {

    /**
     * Starts the service when the app is on screen and it is not running yet. Never starts it from
     * the background, and a start the system refuses is logged and ignored (the push message still
     * covers the owner then).
     *
     * @return true when the service is running or was started, false when it was not started
     */
    boolean start();

    /** Stops the service if it is running. */
    void stop();
}
