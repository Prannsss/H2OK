package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;

/** Gives the stable random id of this app install (not the push token, which changes). */
public interface DeviceIdProvider {

    /**
     * Returns the id of this install. It is created on first use, then stays the same until the app
     * data is cleared or the app is reinstalled.
     *
     * @return a random UUID text
     */
    @NonNull
    String getDeviceId();
}
