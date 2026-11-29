package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import dagger.hilt.android.qualifiers.ApplicationContext;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link IntroSeenStore} backed by SharedPreferences. */
@Singleton
public final class SharedPreferencesIntroSeenStore implements IntroSeenStore {

    private static final String PREFS_NAME = "h2ok_intro";
    private static final String KEY_INTRO_SEEN = "intro_seen";

    private final SharedPreferences preferences;

    /**
     * Creates the store.
     *
     * @param context the application context
     */
    @Inject
    public SharedPreferencesIntroSeenStore(@NonNull @ApplicationContext Context context) {
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public boolean isIntroSeen() {
        return preferences.getBoolean(KEY_INTRO_SEEN, false);
    }

    @Override
    public void markIntroSeen() {
        preferences.edit().putBoolean(KEY_INTRO_SEEN, true).apply();
    }
}
