package com.h2ok.prannsss.app.ui.motion;

import dagger.hilt.EntryPoint;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/** Lets custom views (which Hilt cannot inject) reach the shared {@link Haptics}. */
@EntryPoint
@InstallIn(SingletonComponent.class)
public interface HapticsEntryPoint {

    /**
     * Returns the shared haptics helper.
     *
     * @return the helper
     */
    Haptics haptics();
}
