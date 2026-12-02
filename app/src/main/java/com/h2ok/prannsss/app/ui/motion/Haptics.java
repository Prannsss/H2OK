package com.h2ok.prannsss.app.ui.motion;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.annotation.NonNull;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Light haptic feedback. Does nothing when the in-app vibration switch ({@link HapticsPrefs}) is
 * off, so call sites never check. It follows the phone's own touch-feedback setting because it
 * never forces the feedback ({@code View.performHapticFeedback} without the ignore flags).
 */
@Singleton
public final class Haptics {

    private final HapticsPrefs prefs;

    /**
     * Creates the helper.
     *
     * @param prefs the in-app vibration switch
     */
    @Inject
    public Haptics(@NonNull HapticsPrefs prefs) {
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    /**
     * A short "done" feedback: payment confirmed, mark done.
     *
     * @param view any attached view
     */
    public void confirm(@NonNull View view) {
        Objects.requireNonNull(view, "view");
        if (prefs.isEnabled()) {
            view.performHapticFeedback(confirmConstant(Build.VERSION.SDK_INT));
        }
    }

    /**
     * A very light tick: a segmented choice changed.
     *
     * @param view any attached view
     */
    public void tick(@NonNull View view) {
        Objects.requireNonNull(view, "view");
        if (prefs.isEnabled()) {
            view.performHapticFeedback(tickConstant(Build.VERSION.SDK_INT));
        }
    }

    /** CONFIRM exists from API 30; before that a context click is the closest light feel. */
    static int confirmConstant(int sdk) {
        return sdk >= Build.VERSION_CODES.R ? HapticFeedbackConstants.CONFIRM
                : HapticFeedbackConstants.CONTEXT_CLICK;
    }

    /** SEGMENT_TICK exists from API 34; before that a clock tick is the lightest constant. */
    static int tickConstant(int sdk) {
        return sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? HapticFeedbackConstants.SEGMENT_TICK : HapticFeedbackConstants.CLOCK_TICK;
    }
}
