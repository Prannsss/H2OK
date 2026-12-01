package com.h2ok.prannsss.app.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link LowStockPrefs} backed by SharedPreferences, so it survives the app being closed. */
@Singleton
public final class SharedPreferencesLowStockPrefs implements LowStockPrefs {

    private static final String PREFS_NAME = "h2ok_low_stock";
    private static final String KEY_LOW_IDS = "low_ids";

    private final SharedPreferences preferences;

    /**
     * Creates the store.
     *
     * @param context the application context, required
     */
    @Inject
    public SharedPreferencesLowStockPrefs(@NonNull @ApplicationContext Context context) {
        this.preferences = Objects.requireNonNull(context, "context")
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    @Override
    public Set<String> getLowIds() {
        // The returned set must not be modified, so it is copied.
        Set<String> saved = preferences.getStringSet(KEY_LOW_IDS, null);
        return saved == null ? Set.of() : Set.copyOf(saved);
    }

    @Override
    public void setLowIds(@NonNull Set<String> lowIds) {
        Objects.requireNonNull(lowIds, "lowIds");
        preferences.edit().putStringSet(KEY_LOW_IDS, new HashSet<>(lowIds)).apply();
    }
}
