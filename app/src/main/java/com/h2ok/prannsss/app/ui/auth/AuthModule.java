package com.h2ok.prannsss.app.ui.auth;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the intro store. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class AuthModule {

    /** Binds the SharedPreferences intro store. */
    @Binds
    @Singleton
    abstract IntroSeenStore bindIntroSeenStore(SharedPreferencesIntroSeenStore impl);

    /** Binds the onboarding email choice to the notification switches. */
    @Binds
    abstract OnboardingEmailChoice bindOnboardingEmailChoice(NotificationOnboardingEmailChoice impl);
}
