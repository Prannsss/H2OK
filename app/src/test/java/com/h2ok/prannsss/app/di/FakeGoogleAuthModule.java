package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.data.auth.CredentialStateClearer;
import com.h2ok.prannsss.app.data.auth.GoogleIdTokenProvider;
import com.h2ok.prannsss.app.data.fake.FakeGoogleIdTokenProvider;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.components.SingletonComponent;
import dagger.hilt.testing.TestInstallIn;

import javax.inject.Singleton;

/**
 * Replaces the Credential Manager Google sign-in helpers in Hilt tests, so tapping "Continue with
 * Google" on the sign-in screen gets a fixed token at once instead of opening a system sheet.
 */
@Module
@TestInstallIn(components = SingletonComponent.class, replaces = GoogleAuthModule.class)
public final class FakeGoogleAuthModule {

    private FakeGoogleAuthModule() {
    }

    @Provides
    @Singleton
    static FakeGoogleIdTokenProvider provideFakeTokenProvider() {
        return new FakeGoogleIdTokenProvider();
    }

    @Provides
    static GoogleIdTokenProvider provideTokenProvider(FakeGoogleIdTokenProvider fake) {
        return fake;
    }

    @Provides
    static CredentialStateClearer provideStateClearer() {
        return () -> { };
    }
}
