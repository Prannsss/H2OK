package com.h2ok.prannsss.app.live;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the Android implementations behind the "Station is live" interfaces. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class LiveModule {

    /** Binds the owner's saved live choices. */
    @Binds
    @Singleton
    abstract StationLivePrefs bindPrefs(SharedPreferencesStationLivePrefs impl);

    /** Binds the real service launcher. */
    @Binds
    @Singleton
    abstract LiveServiceLauncher bindLauncher(SystemLiveServiceLauncher impl);

    /** Binds the Settings switch to the controller. */
    @Binds
    @Singleton
    abstract StationLiveSwitch bindSwitch(StationLiveController impl);
}
