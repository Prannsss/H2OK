package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Role;

/**
 * What this phone remembers about its push registration: the last registration that was saved
 * successfully (so the same one is not written again) and the role of the signed-in user (so a push can
 * be matched to the role without a network read). Methods may be called from any thread.
 */
public interface PushRegistrationStore {

    /**
     * Tells whether exactly this registration was already saved successfully.
     *
     * @param uid the user, required
     * @param token the push token, required
     * @param role the role, required
     * @param appVersion the app version, required
     * @return true when it matches the last successful registration
     */
    boolean isRegistered(@NonNull String uid, @NonNull String token, @NonNull Role role,
            @NonNull String appVersion);

    /**
     * Remembers a successful registration.
     *
     * @param uid the user, required
     * @param token the push token, required
     * @param role the role, required
     * @param appVersion the app version, required
     */
    void markRegistered(@NonNull String uid, @NonNull String token, @NonNull Role role,
            @NonNull String appVersion);

    /**
     * Returns the role last seen for a user.
     *
     * @param uid the user, required
     * @return the role, or null when it was not seen for that user
     */
    @Nullable
    Role getRole(@NonNull String uid);

    /**
     * Remembers the role of a user.
     *
     * @param uid the user, required
     * @param role the role, required
     */
    void saveRole(@NonNull String uid, @NonNull Role role);

    /** Forgets the registration and the role (sign-out). */
    void clear();
}
