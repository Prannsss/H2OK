package com.h2ok.prannsss.app.ui.motion;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/** The in-app vibration switch: whether {@link Haptics} may vibrate at all. */
public interface HapticsPrefs {

    /**
     * Tells whether vibration feedback is on. On by default.
     *
     * @return true when the app may give haptic feedback
     */
    boolean isEnabled();

    /**
     * Turns vibration feedback on or off and remembers the choice.
     *
     * @param enabled true to allow haptic feedback
     */
    void setEnabled(boolean enabled);

    /**
     * Observes the switch.
     *
     * @return a LiveData that always holds the current value
     */
    @NonNull
    LiveData<Boolean> observe();
}
