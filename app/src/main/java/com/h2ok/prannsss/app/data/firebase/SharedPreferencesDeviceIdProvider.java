package com.h2ok.prannsss.app.data.firebase;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.data.repo.DeviceIdProvider;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link DeviceIdProvider} that keeps a random UUID in SharedPreferences. */
@Singleton
public final class SharedPreferencesDeviceIdProvider implements DeviceIdProvider {

    private static final String PREFS_NAME = "h2ok_device";
    private static final String KEY_DEVICE_ID = "device_id";

    private final SharedPreferences preferences;

    /**
     * Creates the provider.
     *
     * @param context the application context, required
     */
    @Inject
    public SharedPreferencesDeviceIdProvider(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    @Override
    public synchronized String getDeviceId() {
        String saved = preferences.getString(KEY_DEVICE_ID, null);
        if (saved != null && !saved.isBlank()) {
            return saved;
        }
        String created = UUID.randomUUID().toString();
        preferences.edit().putString(KEY_DEVICE_ID, created).apply();
        return created;
    }
}
