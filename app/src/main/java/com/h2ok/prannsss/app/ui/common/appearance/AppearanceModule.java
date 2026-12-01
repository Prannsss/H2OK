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

    /** Binds the theme choices store. */
    @Binds
    @Singleton
    abstract ThemePrefs bindThemePrefs(SharedPreferencesThemePrefs impl);

    /** Binds the Android version check for Dynamic color. */
    @Binds
    @Singleton
    abstract DynamicColorSupport bindDynamicColorSupport(SystemDynamicColorSupport impl);

    /** Binds the applier to the AppCompat one that the Application also starts. */
    @Binds
    abstract ThemeApplier bindThemeApplier(AppCompatThemeApplier impl);
}
