package com.h2ok.prannsss.app.live;

import java.util.concurrent.atomic.AtomicBoolean;

import javax.inject.Inject;
import javax.inject.Singleton;

/** Tells whether the "Station is live" service is running, so it is not started twice. */
@Singleton
public final class StationLiveRunState {

    private final AtomicBoolean running = new AtomicBoolean();

    /** Creates the state, not running. */
    @Inject
    public StationLiveRunState() {
    }

    /**
     * Tells whether the service is running.
     *
     * @return true between the service's creation and destruction
     */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * Records that the service started or ended.
     *
     * @param value the new state
     */
    public void setRunning(boolean value) {
        running.set(value);
    }
}
