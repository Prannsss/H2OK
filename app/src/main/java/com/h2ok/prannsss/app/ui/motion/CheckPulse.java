package com.h2ok.prannsss.app.ui.motion;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.View;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * A subtle "done" pulse: the view (for example a button with a check icon) scales in from a bit
 * smaller to its normal size. Does nothing when system animations are off.
 */
public final class CheckPulse {

    private static final float START_SCALE = 0.8f;
    private static final int FALLBACK_MS = 300;

    private CheckPulse() {
    }

    /**
     * Plays the pulse once. The view always ends at scale 1, also when the animation is cancelled.
     *
     * @param view the view to pulse
     */
    public static void play(@NonNull View view) {
        Objects.requireNonNull(view, "view");
        if (!Motion.animationsEnabled(view.getContext())) {
            rest(view);
            return;
        }
        view.animate().cancel();
        view.setScaleX(START_SCALE);
        view.setScaleY(START_SCALE);
        view.animate().scaleX(1f).scaleY(1f)
                .setDuration(Motion.duration(view.getContext(),
                        com.google.android.material.R.attr.motionDurationMedium2, FALLBACK_MS))
                .setInterpolator(Motion.interpolator(view.getContext(),
                        com.google.android.material.R.attr.motionEasingEmphasizedDecelerateInterpolator))
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationCancel(Animator animation) {
                        rest(view);
                    }

                    @Override
                    public void onAnimationEnd(Animator animation) {
                        rest(view);
                    }
                })
                .start();
    }

    /**
     * Stops the pulse and puts the view at its normal size. Call when a row is recycled.
     *
     * @param view the view
     */
    public static void cancel(@NonNull View view) {
        Objects.requireNonNull(view, "view");
        view.animate().cancel();
        rest(view);
    }

    private static void rest(@NonNull View view) {
        view.setScaleX(1f);
        view.setScaleY(1f);
    }
}
