package com.h2ok.prannsss.app.live;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link StationLivePrefs} kept in SharedPreferences, so the choices stay on this phone. */
@Singleton
public final class SharedPreferencesStationLivePrefs implements StationLivePrefs {

    private static final String PREFS_NAME = "h2ok_station_live";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_STOPPED_FOR = "stopped_for";
    private static final boolean DEFAULT_ENABLED = true;

    private final SharedPreferences preferences;
    private final MutableLiveData<Boolean> enabled = new MutableLiveData<>();

    /**
     * Creates the store and loads the saved choice.
     *
     * @param context the application context, required
     */
    @Inject
    public SharedPreferencesStationLivePrefs(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        enabled.setValue(isEnabled());
    }

    @Override
    public boolean isEnabled() {
        return preferences.getBoolean(KEY_ENABLED, DEFAULT_ENABLED);
    }

    @Override
    public void setEnabled(boolean value) {
        preferences.edit().putBoolean(KEY_ENABLED, value).apply();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            enabled.setValue(value);
        } else {
            enabled.postValue(value);
        }
    }

    @NonNull
    @Override
    public LiveData<Boolean> observeEnabled() {
        return enabled;
    }

    @Nullable
    @Override
    public LocalDate getStoppedFor() {
        String text = preferences.getString(KEY_STOPPED_FOR, null);
        if (text == null) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeException e) {
            // A damaged value counts as "never stopped"; the next stop writes a good one.
            return null;
        }
    }

    @Override
    public void setStoppedFor(@NonNull LocalDate day) {
        preferences.edit().putString(KEY_STOPPED_FOR, Objects.requireNonNull(day, "day").toString()).apply();
    }
}
