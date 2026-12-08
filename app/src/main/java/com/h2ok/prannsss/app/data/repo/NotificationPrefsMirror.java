package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.notifications.NotificationSettings;

/**
 * Keeps a copy of the in-app notification switches on the user's profile
 * ({@code users/{uid}.notificationPrefs}) so the push worker respects them when it sends.
 */
public interface NotificationPrefsMirror {

    /**
     * Writes the switches to the profile of this user, replacing the earlier copy.
     *
     * @param uid the signed-in user's Firebase uid, required
     * @param settings the switches to copy, required
     * @param callback receives success, or an error (for example {@code NOT_FOUND} while the profile
     *        does not exist yet)
     */
    void write(@NonNull String uid, @NonNull NotificationSettings settings, @NonNull Callback<Void> callback);
}
