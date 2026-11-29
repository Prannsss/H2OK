package com.h2ok.prannsss.app.data.auth;

import android.content.Context;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialInterruptedException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;

import javax.inject.Inject;

/** {@link GoogleIdTokenProvider} using AndroidX Credential Manager and Sign in with Google. */
public final class CredentialManagerGoogleIdTokenProvider implements GoogleIdTokenProvider {

    /** Creates the provider. */
    @Inject
    public CredentialManagerGoogleIdTokenProvider() {
    }

    @Override
    public void requestIdToken(@NonNull Context activityContext,
            @NonNull Callback<String> callback) {
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(
                activityContext.getString(R.string.default_web_client_id)).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
        CredentialManager.create(activityContext).getCredentialAsync(
                activityContext, request, new CancellationSignal(),
                ContextCompat.getMainExecutor(activityContext),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        callback.onResult(toResult(response.getCredential()));
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        callback.onResult(Result.failure(toError(e)));
                    }
                });
    }

    private static Result<String> toResult(Credential credential) {
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                .equals(credential.getType())) {
            try {
                return Result.success(GoogleIdTokenCredential
                        .createFrom(((CustomCredential) credential).getData()).getIdToken());
            } catch (Exception e) {
                // Kotlin's GoogleIdTokenParsingException is not declared, so Java sees only Exception.
                return Result.failure(new AppError(AppError.Kind.UNKNOWN,
                        "Could not read the Google ID token", e));
            }
        }
        return Result.failure(AppError.of(AppError.Kind.UNKNOWN,
                "Unexpected credential type: " + credential.getType()));
    }

    private static AppError toError(GetCredentialException e) {
        if (e instanceof GetCredentialCancellationException) {
            return new AppError(AppError.Kind.CANCELLED, "Sign-in was cancelled", e);
        }
        if (e instanceof NoCredentialException) {
            return new AppError(AppError.Kind.NOT_FOUND, "No Google account on this device", e);
        }
        if (e instanceof GetCredentialInterruptedException) {
            return new AppError(AppError.Kind.UNKNOWN, "Sign-in was interrupted", e);
        }
        return new AppError(AppError.Kind.UNKNOWN, "Credential Manager failed", e);
    }
}
