package com.h2ok.prannsss.app.notifications.push;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Role;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link PushRegistrationStore} in SharedPreferences. */
@Singleton
public final class SharedPreferencesPushRegistrationStore implements PushRegistrationStore {

    private static final String PREFS_NAME = "h2ok_push";
    private static final String KEY_REGISTERED = "registered";
    private static final String KEY_ROLE_UID = "role_uid";
    private static final String KEY_ROLE = "role";
    private static final char SEPARATOR = '\n';

    private final SharedPreferences preferences;

    /**
     * Creates the store.
     *
     * @param context the application context, required
     */
    @Inject
    public SharedPreferencesPushRegistrationStore(@NonNull @ApplicationContext Context context) {
        this.preferences = Objects.requireNonNull(context, "context")
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public boolean isRegistered(@NonNull String uid, @NonNull String token, @NonNull Role role,
            @NonNull String appVersion) {
        return key(uid, token, role, appVersion).equals(preferences.getString(KEY_REGISTERED, null));
    }

    @Override
    public void markRegistered(@NonNull String uid, @NonNull String token, @NonNull Role role,
            @NonNull String appVersion) {
        preferences.edit().putString(KEY_REGISTERED, key(uid, token, role, appVersion)).apply();
    }

    @Nullable
    @Override
    public Role getRole(@NonNull String uid) {
        Objects.requireNonNull(uid, "uid");
        if (!uid.equals(preferences.getString(KEY_ROLE_UID, null))) {
            return null;
        }
        String wire = preferences.getString(KEY_ROLE, null);
        if (wire == null) {
            return null;
        }
        try {
            return Role.fromWire(wire);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    @Override
    public void saveRole(@NonNull String uid, @NonNull Role role) {
        Objects.requireNonNull(uid, "uid");
        Objects.requireNonNull(role, "role");
        preferences.edit().putString(KEY_ROLE_UID, uid).putString(KEY_ROLE, role.wireValue()).apply();
    }

    @Override
    public void clear() {
        preferences.edit().clear().apply();
    }

    private static String key(String uid, String token, Role role, String appVersion) {
        Objects.requireNonNull(uid, "uid");
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(appVersion, "appVersion");
        return uid + SEPARATOR + token + SEPARATOR + role.wireValue() + SEPARATOR + appVersion;
    }
}
