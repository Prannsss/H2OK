package com.h2ok.prannsss.app.data.auth;

import android.content.Context;
import android.os.CancellationSignal;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.exceptions.ClearCredentialException;

import dagger.hilt.android.qualifiers.ApplicationContext;

import javax.inject.Inject;

/** {@link CredentialStateClearer} backed by AndroidX Credential Manager. */
public final class CredentialManagerStateClearer implements CredentialStateClearer {

    private static final String TAG = "CredentialStateClearer";

    private final Context appContext;

    /**
     * Creates the clearer.
     *
     * @param appContext the application context
     */
    @Inject
    public CredentialManagerStateClearer(@ApplicationContext @NonNull Context appContext) {
        this.appContext = appContext;
    }

    @Override
    public void clear() {
        CredentialManager.create(appContext).clearCredentialStateAsync(
                new ClearCredentialStateRequest(), new CancellationSignal(),
                ContextCompat.getMainExecutor(appContext),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) {
                        // Nothing to do: the device forgot the selected account.
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(TAG, "Could not clear credential state", e);
                    }
                });
    }
}
