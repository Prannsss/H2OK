package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.firestore.FieldValue;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts a {@link DeviceRegistration} to the {@code users/{uid}/devices/{deviceId}} document. The
 * Security Rules want exactly {@code token, platform, role, appVersion, updatedAt}; the uid and the
 * device id are in the path, not in the document.
 */
public final class DeviceMapper {

    private DeviceMapper() {
    }

    /**
     * Converts a registration to its stored fields.
     *
     * @param registration the registration, required
     * @return a mutable map with exactly the five stored keys; {@code updatedAt} is the server time
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull DeviceRegistration registration) {
        Objects.requireNonNull(registration, "registration");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.DEVICE_TOKEN, registration.getToken());
        map.put(FirestorePaths.DEVICE_PLATFORM, FirestorePaths.PLATFORM_ANDROID);
        map.put(FirestorePaths.DEVICE_ROLE, registration.getRole().wireValue());
        map.put(FirestorePaths.DEVICE_APP_VERSION, registration.getAppVersion());
        map.put(FirestorePaths.UPDATED_AT, FieldValue.serverTimestamp());
        return map;
    }
}
