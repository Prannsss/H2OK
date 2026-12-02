package com.h2ok.prannsss.app.ui.motion;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link HapticsPrefs} backed by SharedPreferences, so the choice stays on this device. */
@Singleton
public final class SharedPreferencesHapticsPrefs implements HapticsPrefs {

    private static final String PREFS_NAME = "h2ok_motion";
    private static final String KEY_ENABLED = "haptics_enabled";
    private static final boolean DEFAULT_ENABLED = true;

    private final SharedPreferences preferences;
    private final MutableLiveData<Boolean> enabled = new MutableLiveData<>();

    /**
     * Creates the store and loads the saved choice.
     *
     * @param context the application context
     */
    @Inject
    public SharedPreferencesHapticsPrefs(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        enabled.setValue(preferences.getBoolean(KEY_ENABLED, DEFAULT_ENABLED));
    }

    @Override
    public boolean isEnabled() {
        return preferences.getBoolean(KEY_ENABLED, DEFAULT_ENABLED);
    }

    @Override
    public void setEnabled(boolean value) {
        preferences.edit().putBoolean(KEY_ENABLED, value).apply();
        enabled.setValue(value);
    }

    @NonNull
    @Override
    public LiveData<Boolean> observe() {
        return enabled;
    }
}
