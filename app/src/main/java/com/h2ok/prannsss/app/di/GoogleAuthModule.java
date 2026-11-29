package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.data.auth.CredentialManagerGoogleIdTokenProvider;
import com.h2ok.prannsss.app.data.auth.CredentialManagerStateClearer;
import com.h2ok.prannsss.app.data.auth.CredentialStateClearer;
import com.h2ok.prannsss.app.data.auth.GoogleIdTokenProvider;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/** Binds the Credential Manager helpers used for Google sign-in, re-authentication and sign-out. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class GoogleAuthModule {

    /** Binds the Credential Manager token provider. */
    @Binds
    abstract GoogleIdTokenProvider bindGoogleIdTokenProvider(
            CredentialManagerGoogleIdTokenProvider impl);

    /** Binds the Credential Manager state clearer. */
    @Binds
    abstract CredentialStateClearer bindCredentialStateClearer(CredentialManagerStateClearer impl);
}
