package com.h2ok.prannsss.app.data.firebase;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/** {@link PresetSeedMarker} kept in SharedPreferences. */
@Singleton
public final class SharedPreferencesPresetSeedMarker implements PresetSeedMarker {

    private static final String PREFS_NAME = "h2ok_maintenance";
    private static final String KEY_SEEDED = "presets_seeded";

    private final SharedPreferences preferences;

    /**
     * Creates the marker.
     *
     * @param context the application context
     */
    @Inject
    public SharedPreferencesPresetSeedMarker(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public boolean isSeeded() {
        return preferences.getBoolean(KEY_SEEDED, false);
    }

    @Override
    public void markSeeded() {
        preferences.edit().putBoolean(KEY_SEEDED, true).apply();
    }
}
