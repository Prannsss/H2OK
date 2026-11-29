package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.domain.model.UserProfile;

/** Sign-in state and account lifecycle. Hides the auth backend. */
public interface AuthRepository {

    /**
     * Returns the signed-in user's id.
     *
     * @return the uid, or null when signed out
     */
    @Nullable
    String currentUid();

    /**
     * Returns the signed-in user's email.
     *
     * @return the email, or null when signed out or unknown
     */
    @Nullable
    String currentEmail();

    /**
     * Signs in with a Google ID token, resolves the role, creates the profile if missing and
     * (for the owner) seeds the station settings.
     *
     * @param idToken the Google ID token, not null
     * @param callback receives the stored profile or an error
     */
    void signInWithGoogleIdToken(@NonNull String idToken, @NonNull Callback<UserProfile> callback);

    /** Signs out the current user and forgets the device's Google sign-in state. */
    void signOut();

    /**
     * Re-authenticates the user with a fresh Google ID token, then deletes the user's data and
     * finally the sign-in account. Nothing is deleted when re-authentication fails, so a failed
     * attempt never leaves a signed-in user without data.
     *
     * @param idToken a fresh Google ID token for the signed-in account, not null
     * @param callback receives success or an error
     */
    void reauthenticateAndDeleteAccount(@NonNull String idToken, @NonNull Callback<Void> callback);
}
