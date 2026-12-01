package com.h2ok.prannsss.app.ui.common.appearance;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link ThemePrefs} backed by SharedPreferences, so the choice stays on this device. */
@Singleton
public final class SharedPreferencesThemePrefs implements ThemePrefs {

    private static final String PREFS_NAME = "h2ok_appearance";
    private static final String KEY_MODE = "theme_mode";
    private static final String KEY_DYNAMIC_COLOR = "theme_dynamic_color";

    private final SharedPreferences preferences;
    private final MutableLiveData<ThemeSettings> settings = new MutableLiveData<>();

    /**
     * Creates the store and loads the saved settings.
     *
     * @param context the application context
     */
    @Inject
    public SharedPreferencesThemePrefs(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        settings.setValue(load());
    }

    @NonNull
    @Override
    public LiveData<ThemeSettings> observe() {
        return settings;
    }

    @NonNull
    @Override
    public ThemeSettings get() {
        ThemeSettings value = settings.getValue();
        return value != null ? value : ThemeSettings.DEFAULT;
    }

    @Override
    public void setMode(@NonNull ThemeMode mode) {
        Objects.requireNonNull(mode, "mode");
        preferences.edit().putString(KEY_MODE, mode.name()).apply();
        settings.setValue(get().withMode(mode));
    }

    @Override
    public void setDynamicColor(boolean enabled) {
        preferences.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply();
        settings.setValue(get().withDynamicColor(enabled));
    }

    private ThemeSettings load() {
        ThemeMode mode = ThemeSettings.DEFAULT.getMode();
        String saved = preferences.getString(KEY_MODE, null);
        if (saved != null) {
            try {
                mode = ThemeMode.valueOf(saved);
            } catch (IllegalArgumentException unknown) {
                // A value written by another app version: keep following the phone.
                mode = ThemeSettings.DEFAULT.getMode();
            }
        }
        return new ThemeSettings(mode, preferences.getBoolean(KEY_DYNAMIC_COLOR, false));
    }
}
