package com.h2ok.prannsss.app.ui.motion;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the vibration switch store. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class HapticsModule {

    /** Binds the SharedPreferences implementation. */
    @Binds
    @Singleton
    abstract HapticsPrefs bindHapticsPrefs(SharedPreferencesHapticsPrefs impl);
}
