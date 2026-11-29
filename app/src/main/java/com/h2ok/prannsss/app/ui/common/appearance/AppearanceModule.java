package com.h2ok.prannsss.app.ui.common.appearance;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the navigation appearance store. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class AppearanceModule {

    /** Binds the SharedPreferences implementation. */
    @Binds
    @Singleton
    abstract NavigationPrefs bindNavigationPrefs(SharedPreferencesNavigationPrefs impl);
}
