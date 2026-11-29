package com.h2ok.prannsss.app.di;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import java.time.Clock;

/** Provides the clock so ViewModels can be tested with a fixed one. */
@Module
@InstallIn(SingletonComponent.class)
public final class ClockModule {

    private ClockModule() {
    }

    /** Provides the system clock in the device zone. */
    @Provides
    static Clock provideClock() {
        return Clock.systemDefaultZone();
    }
}
