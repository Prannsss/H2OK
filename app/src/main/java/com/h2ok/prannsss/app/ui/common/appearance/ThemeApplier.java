package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;

/** Puts a theme choice into effect for the whole app. */
@FunctionalInterface
public interface ThemeApplier {

    /**
     * Applies the light/dark choice; open screens redraw by themselves.
     *
     * @param mode the choice, required
     */
    void applyMode(@NonNull ThemeMode mode);
}
