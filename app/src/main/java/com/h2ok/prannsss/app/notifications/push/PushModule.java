package com.h2ok.prannsss.app.notifications.push;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Named;
import javax.inject.Singleton;

import com.h2ok.prannsss.app.BuildConfig;

/** Binds the push pieces to their Android and Firebase implementations. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class PushModule {

    /** Binds where the push token comes from. */
    @Binds
    @Singleton
    abstract PushTokenSource bindTokenSource(FirebasePushTokenSource impl);

    /** Binds the role lookup. */
    @Binds
    @Singleton
    abstract PushRoleSource bindRoleSource(ProfilePushRoleSource impl);

    /** Binds the remembered registration. */
    @Binds
    @Singleton
    abstract PushRegistrationStore bindRegistrationStore(SharedPreferencesPushRegistrationStore impl);

    /** Binds the sign-out step. */
    @Binds
    abstract PushSignOutStep bindSignOutStep(PushTokenSync impl);

    /** Binds the tracker notification. */
    @Binds
    @Singleton
    abstract TrackerSink bindTrackerSink(SystemTrackerSink impl);

    /** Binds the push words. */
    @Binds
    @Singleton
    abstract PushTexts bindPushTexts(ResourcePushTexts impl);

    /** Provides the app version name sent with the registration. */
    @Provides
    @Named("appVersion")
    static String provideAppVersion() {
        return BuildConfig.VERSION_NAME;
    }
}
