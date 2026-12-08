package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * One phone's push registration: who it belongs to, which app install it is, the Firebase Cloud
 * Messaging token to send to, the role the person has and the app version. Immutable. Stored at
 * {@code users/{uid}/devices/{deviceId}}; the push worker reads it to know where to send.
 */
public final class DeviceRegistration {

    /** Longest push token the Security Rules accept. */
    public static final int MAX_TOKEN_LENGTH = 4096;

    /** Longest app version text the Security Rules accept. */
    public static final int MAX_APP_VERSION_LENGTH = 64;

    /** Longest device id the Security Rules accept. */
    public static final int MAX_DEVICE_ID_LENGTH = 128;

    private final String uid;
    private final String deviceId;
    private final String token;
    private final Role role;
    private final String appVersion;

    private DeviceRegistration(String uid, String deviceId, String token, Role role, String appVersion) {
        this.uid = requireText(uid, "uid", Integer.MAX_VALUE);
        this.deviceId = requireText(deviceId, "deviceId", MAX_DEVICE_ID_LENGTH);
        this.token = requireText(token, "token", MAX_TOKEN_LENGTH);
        this.role = Objects.requireNonNull(role, "role");
        this.appVersion = requireText(appVersion, "appVersion", MAX_APP_VERSION_LENGTH);
    }

    /**
     * Creates a registration.
     *
     * @param uid the signed-in user's Firebase uid, required, not blank
     * @param deviceId the stable id of this app install, required, 1 to 128 characters
     * @param token the current push token, required, 1 to 4096 characters
     * @param role the role of the signed-in user, required
     * @param appVersion the app version name, required, 1 to 64 characters
     * @return the registration
     * @throws IllegalArgumentException if a text is blank or too long
     */
    @NonNull
    public static DeviceRegistration of(@NonNull String uid, @NonNull String deviceId, @NonNull String token,
            @NonNull Role role, @NonNull String appVersion) {
        return new DeviceRegistration(uid, deviceId, token, role, appVersion);
    }

    private static String requireText(String value, String name, int max) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        if (value.length() > max) {
            throw new IllegalArgumentException(name + " must be at most " + max + " characters");
        }
        return value;
    }

    /**
     * Returns the user the phone belongs to.
     *
     * @return the Firebase uid
     */
    @NonNull
    public String getUid() {
        return uid;
    }

    /**
     * Returns the id of this app install.
     *
     * @return the device id
     */
    @NonNull
    public String getDeviceId() {
        return deviceId;
    }

    /**
     * Returns the push token to send to.
     *
     * @return the Firebase Cloud Messaging registration token
     */
    @NonNull
    public String getToken() {
        return token;
    }

    /**
     * Returns the role of the signed-in user.
     *
     * @return the role
     */
    @NonNull
    public Role getRole() {
        return role;
    }

    /**
     * Returns the app version name.
     *
     * @return the version text
     */
    @NonNull
    public String getAppVersion() {
        return appVersion;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DeviceRegistration)) {
            return false;
        }
        DeviceRegistration other = (DeviceRegistration) o;
        return uid.equals(other.uid) && deviceId.equals(other.deviceId) && token.equals(other.token)
                && role == other.role && appVersion.equals(other.appVersion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uid, deviceId, token, role, appVersion);
    }

    /** Leaves the token out, so a log line never carries it. */
    @NonNull
    @Override
    public String toString() {
        return "DeviceRegistration{uid=" + uid + ", deviceId=" + deviceId + ", role=" + role
                + ", appVersion=" + appVersion + '}';
    }
}
