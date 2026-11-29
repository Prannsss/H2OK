package com.h2ok.prannsss.app.ui.common.appearance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** Exposes the navigation appearance to the shells and to the Appearance screen. */
@HiltViewModel
public class AppearanceViewModel extends ViewModel {

    private final NavigationPrefs prefs;

    /**
     * Creates the view model.
     *
     * @param prefs the appearance store
     */
    @Inject
    public AppearanceViewModel(@NonNull NavigationPrefs prefs) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /** The current navigation appearance. */
    @NonNull
    public LiveData<NavigationAppearance> getAppearance() {
        return prefs.observe();
    }

    /** Chooses the bar style; ignored when it is already selected. */
    public void selectStyle(@NonNull NavigationStyle style) {
        Objects.requireNonNull(style, "style");
        NavigationAppearance current = prefs.observe().getValue();
        if (current == null || current.getStyle() != style) {
            prefs.setStyle(style);
        }
    }

    /** Shows or hides the item names; ignored when unchanged. */
    public void setShowLabels(boolean showLabels) {
        NavigationAppearance current = prefs.observe().getValue();
        if (current == null || current.isShowLabels() != showLabels) {
            prefs.setShowLabels(showLabels);
        }
    }
}
