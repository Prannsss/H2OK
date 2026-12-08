package com.h2ok.prannsss.app.live;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/** The "Keep station live while open" switch of the owner's Notifications screen. */
public interface StationLiveSwitch {

    /**
     * Observes the switch.
     *
     * @return a LiveData that always holds the current state
     */
    @NonNull
    LiveData<Boolean> observeEnabled();

    /**
     * Turns the live service on or off. Off stops a running service and prevents starts.
     *
     * @param enabled the new state
     */
    void setEnabled(boolean enabled);
}
