package com.h2ok.prannsss.app.ui.common.appearance;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * {@link ThemeApplier} on AppCompat. {@link #start} runs once from the Application before any screen
 * draws: it sets the night mode and registers Material's Dynamic color with a precondition that reads
 * the saved choice every time a screen is created. Turning Dynamic color on or off therefore takes
 * effect for each screen created afterwards (the Appearance screen recreates itself to show it at once),
 * and nothing has to be unregistered.
 */
@Singleton
public final class AppCompatThemeApplier implements ThemeApplier {

    private final ThemePrefs prefs;
    private final DynamicColorSupport support;

    /**
     * Creates the applier.
     *
     * @param prefs the saved choices
     * @param support tells whether the phone can use Dynamic color
     */
    @Inject
    public AppCompatThemeApplier(@NonNull ThemePrefs prefs, @NonNull DynamicColorSupport support) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.support = Objects.requireNonNull(support, "support");
    }

    /**
     * Applies the saved choices and watches new screens. Call once from {@code Application.onCreate}.
     *
     * @param application the application, required
     */
    public void start(@NonNull Application application) {
        Objects.requireNonNull(application, "application");
        applyMode(prefs.get().getMode());
        if (support.isAvailable()) {
            DynamicColors.applyToActivitiesIfAvailable(application, new DynamicColorsOptions.Builder()
                    .setPrecondition((activity, theme) -> prefs.get().isDynamicColor()).build());
        }
    }

    @Override
    public void applyMode(@NonNull ThemeMode mode) {
        AppCompatDelegate.setDefaultNightMode(nightModeOf(Objects.requireNonNull(mode, "mode")));
    }

    /** Maps the choice to AppCompat's night mode constant. */
    static int nightModeOf(@NonNull ThemeMode mode) {
        switch (mode) {
            case LIGHT:
                return AppCompatDelegate.MODE_NIGHT_NO;
            case DARK:
                return AppCompatDelegate.MODE_NIGHT_YES;
            case SYSTEM:
            default:
                return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
    }
}
