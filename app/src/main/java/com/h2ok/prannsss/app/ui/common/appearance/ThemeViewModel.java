package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and actions of the Theme section of the Appearance screen. */
@HiltViewModel
public class ThemeViewModel extends ViewModel {

    private final ThemePrefs prefs;
    private final ThemeApplier applier;
    private final DynamicColorSupport support;

    /**
     * Creates the view model.
     *
     * @param prefs the saved choices
     * @param applier puts a light/dark choice into effect
     * @param support tells whether Dynamic color can be offered
     */
    @Inject
    public ThemeViewModel(@NonNull ThemePrefs prefs, @NonNull ThemeApplier applier,
            @NonNull DynamicColorSupport support) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.applier = Objects.requireNonNull(applier, "applier");
        this.support = Objects.requireNonNull(support, "support");
    }

    /** The current theme choices. */
    @NonNull
    public LiveData<ThemeSettings> getSettings() {
        return prefs.observe();
    }

    /** Whether the Dynamic color switch should be shown (Android 12 and later). */
    public boolean isDynamicColorAvailable() {
        return support.isAvailable();
    }

    /** Chooses System, Light or Dark and applies it at once; ignored when unchanged. */
    public void selectMode(@NonNull ThemeMode mode) {
        Objects.requireNonNull(mode, "mode");
        if (prefs.get().getMode() == mode) {
            return;
        }
        prefs.setMode(mode);
        applier.applyMode(mode);
    }

    /**
     * Turns Dynamic color on or off; ignored when unchanged or when the phone cannot use it.
     *
     * @param enabled the new state
     * @return true when the choice changed, so the screen should recreate itself to show it
     */
    public boolean setDynamicColor(boolean enabled) {
        if (!support.isAvailable() || prefs.get().isDynamicColor() == enabled) {
            return false;
        }
        prefs.setDynamicColor(enabled);
        return true;
    }
}
