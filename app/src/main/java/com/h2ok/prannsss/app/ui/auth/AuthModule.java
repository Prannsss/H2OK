package com.h2ok.prannsss.app.ui.auth;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds the auth screens' platform helpers. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class AuthModule {

    /** Binds the SharedPreferences intro store. */
    @Binds
    @Singleton
    abstract IntroSeenStore bindIntroSeenStore(SharedPreferencesIntroSeenStore impl);

    /** Binds the Credential Manager token provider. */
    @Binds
    abstract GoogleIdTokenProvider bindGoogleIdTokenProvider(
            CredentialManagerGoogleIdTokenProvider impl);
}
