package com.h2ok.prannsss.app.data.auth;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Callback;

/** Obtains a Google ID token from the device (hides Credential Manager so tests can fake it). */
public interface GoogleIdTokenProvider {

    /**
     * Shows the Google account chooser and returns an ID token. Also used to re-authenticate
     * before sensitive actions such as deleting the account.
     *
     * <p>Failure kinds: {@code CANCELLED} when the user dismissed the sheet, {@code NOT_FOUND}
     * when the phone has no Google account, {@code UNKNOWN} otherwise (including an
     * interrupted sheet).
     *
     * @param activityContext an activity context to host the sheet; implementations must not
     *                        keep it after the callback
     * @param callback receives the token or an error on the main thread
     */
    void requestIdToken(@NonNull Context activityContext, @NonNull Callback<String> callback);
}
