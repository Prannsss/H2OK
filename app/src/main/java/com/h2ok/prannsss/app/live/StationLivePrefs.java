package com.h2ok.prannsss.app.live;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.time.LocalDate;

/**
 * What the owner chose for the "Station is live" service on this phone: whether it is switched on
 * (on by default) and the day "Stop for today" was last pressed.
 */
public interface StationLivePrefs {

    /**
     * Tells whether "Keep station live while open" is on.
     *
     * @return true unless the owner switched it off
     */
    boolean isEnabled();

    /**
     * Saves the switch.
     *
     * @param enabled the new state
     */
    void setEnabled(boolean enabled);

    /**
     * Observes the switch.
     *
     * @return a LiveData that always holds the current state
     */
    @NonNull
    LiveData<Boolean> observeEnabled();

    /**
     * Returns the day "Stop for today" was last pressed.
     *
     * @return the date in the station's zone, or null if never
     */
    @Nullable
    LocalDate getStoppedFor();

    /**
     * Remembers that the owner pressed "Stop for today".
     *
     * @param day the day to stay off, required
     */
    void setStoppedFor(@NonNull LocalDate day);
}
