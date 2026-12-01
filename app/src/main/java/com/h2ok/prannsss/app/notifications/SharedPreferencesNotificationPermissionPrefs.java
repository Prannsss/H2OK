package com.h2ok.prannsss.app.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link NotificationPermissionPrefs} kept in SharedPreferences, so the flag is per phone. */
@Singleton
public final class SharedPreferencesNotificationPermissionPrefs implements NotificationPermissionPrefs {

    private static final String PREFS_NAME = "h2ok_notifications";
    private static final String KEY_PROMPTED = "permission_prompted";

    private final SharedPreferences preferences;

    /**
     * Creates the store.
     *
     * @param context the application context, required
     */
    @Inject
    public SharedPreferencesNotificationPermissionPrefs(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public boolean wasPrompted() {
        return preferences.getBoolean(KEY_PROMPTED, false);
    }

    @Override
    public void markPrompted() {
        preferences.edit().putBoolean(KEY_PROMPTED, true).apply();
    }
}
