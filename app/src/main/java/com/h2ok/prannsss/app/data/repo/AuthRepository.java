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

    /** Signs out the current user. */
    void signOut();

    /**
     * Deletes the user's data and then the sign-in account.
     *
     * @param callback receives success, or an error such as REQUIRES_RECENT_LOGIN
     */
    void deleteAccount(@NonNull Callback<Void> callback);
}
