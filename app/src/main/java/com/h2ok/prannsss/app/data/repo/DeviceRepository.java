package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;

/**
 * The push registrations of this phone ({@code users/{uid}/devices/{deviceId}}). The push worker
 * reads them to know which tokens to send to; the app only writes its own.
 */
public interface DeviceRepository {

    /**
     * Saves (creates or replaces) this phone's registration, stamping {@code updatedAt} with the
     * server time. Call it after sign-in and whenever the push token changes.
     *
     * @param registration the registration, required
     * @param callback receives success or an error
     */
    void register(@NonNull DeviceRegistration registration, @NonNull Callback<Void> callback);

    /**
     * Deletes this phone's registration for the signed-in user, so no more pushes arrive for that
     * account. Call it <b>before</b> signing out (the rules need the user still signed in). Deleting
     * a registration that is not there succeeds.
     *
     * @param deviceId the id of this app install, required
     * @param callback receives success, or {@code NOT_SIGNED_IN} when nobody is signed in
     */
    void unregister(@NonNull String deviceId, @NonNull Callback<Void> callback);
}
