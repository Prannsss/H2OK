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

/** {@link NavigationPrefs} backed by SharedPreferences, so the choice stays on this device. */
@Singleton
public final class SharedPreferencesNavigationPrefs implements NavigationPrefs {

    private static final String PREFS_NAME = "h2ok_appearance";
    private static final String KEY_STYLE = "navigation_style";
    private static final String KEY_SHOW_LABELS = "navigation_show_labels";

    private final SharedPreferences preferences;
    private final MutableLiveData<NavigationAppearance> appearance = new MutableLiveData<>();

    /**
     * Creates the store and loads the saved appearance.
     *
     * @param context the application context
     */
    @Inject
    public SharedPreferencesNavigationPrefs(@NonNull @ApplicationContext Context context) {
        Objects.requireNonNull(context, "context");
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        appearance.setValue(load());
    }

    @NonNull
    @Override
    public LiveData<NavigationAppearance> observe() {
        return appearance;
    }

    @Override
    public void setStyle(@NonNull NavigationStyle style) {
        Objects.requireNonNull(style, "style");
        preferences.edit().putString(KEY_STYLE, style.name()).apply();
        appearance.setValue(current().withStyle(style));
    }

    @Override
    public void setShowLabels(boolean showLabels) {
        preferences.edit().putBoolean(KEY_SHOW_LABELS, showLabels).apply();
        appearance.setValue(current().withShowLabels(showLabels));
    }

    private NavigationAppearance current() {
        NavigationAppearance value = appearance.getValue();
        return value != null ? value : NavigationAppearance.DEFAULT;
    }

    private NavigationAppearance load() {
        NavigationStyle style = NavigationAppearance.DEFAULT.getStyle();
        String saved = preferences.getString(KEY_STYLE, null);
        if (saved != null) {
            try {
                style = NavigationStyle.valueOf(saved);
            } catch (IllegalArgumentException unknown) {
                // A value written by another app version: keep the default style.
                style = NavigationAppearance.DEFAULT.getStyle();
            }
        }
        boolean labels = preferences.getBoolean(KEY_SHOW_LABELS,
                NavigationAppearance.DEFAULT.isShowLabels());
        return new NavigationAppearance(style, labels);
    }
}
