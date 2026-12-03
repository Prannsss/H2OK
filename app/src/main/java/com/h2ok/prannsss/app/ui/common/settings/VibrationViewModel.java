package com.h2ok.prannsss.app.ui.common.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.ui.motion.HapticsPrefs;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and action of the Vibration switch shown in the owner's Settings and the buyer's Profile. */
@HiltViewModel
public class VibrationViewModel extends ViewModel {

    private final HapticsPrefs prefs;

    /**
     * Creates the view model.
     *
     * @param prefs the vibration switch store
     */
    @Inject
    public VibrationViewModel(@NonNull HapticsPrefs prefs) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /** Whether the app may vibrate; on by default. */
    @NonNull
    public LiveData<Boolean> isEnabled() {
        return prefs.observe();
    }

    /** Turns vibration on or off; ignored when unchanged. */
    public void setEnabled(boolean enabled) {
        if (prefs.isEnabled() != enabled) {
            prefs.setEnabled(enabled);
        }
    }
}
