package com.h2ok.prannsss.app.data.firebase;

/**
 * Remembers on this phone that the starting maintenance tasks were added (or that the station
 * already had tasks), so tasks the owner later deletes are not added back.
 */
public interface PresetSeedMarker {

    /** Whether the starting tasks were added or found here before. */
    boolean isSeeded();

    /** Records that the starting tasks are no longer needed on this phone. */
    void markSeeded();
}
