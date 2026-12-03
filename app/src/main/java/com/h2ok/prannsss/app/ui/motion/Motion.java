package com.h2ok.prannsss.app.ui.motion;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.SpringForce;

import com.google.android.material.motion.MotionUtils;

import java.util.Objects;

/**
 * Shared lookups for motion: the "animations off" check and theme springs, durations and
 * interpolators with safe fallbacks. Holds no state and never keeps a {@link Context}.
 */
public final class Motion {

    private static final float DEFAULT_DAMPING_RATIO = 0.9f;
    private static final float DEFAULT_STIFFNESS = 700f;
    private static final float ANIMATOR_SCALE_OFF = 0f;

    private Motion() {
    }

    /**
     * Tells whether animations should run. False when the user turned system animations off
     * (animator duration scale 0) or the system disables animators (for example power saving).
     *
     * @param context any context, used to read the system setting
     * @return true when motion is allowed
     */
    public static boolean animationsEnabled(@NonNull Context context) {
        Objects.requireNonNull(context, "context");
        float scale = Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale != ANIMATOR_SCALE_OFF && ValueAnimator.areAnimatorsEnabled();
    }

    /**
     * Resolves a spring from the theme, for example {@code R.attr.motionSpringDefaultSpatial}.
     * Falls back to a high-damping spring when the theme has none.
     *
     * @param context a themed context
     * @param springAttr the theme attribute that points to a spring style
     * @return a new spring force (springs are mutable, so every call returns a fresh one)
     */
    @NonNull
    public static SpringForce spring(@NonNull Context context, @AttrRes int springAttr) {
        Objects.requireNonNull(context, "context");
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(springAttr, value, true)
                && value.resourceId != 0) {
            return MotionUtils.resolveThemeSpringForce(context, springAttr, value.resourceId);
        }
        return new SpringForce().setDampingRatio(DEFAULT_DAMPING_RATIO)
                .setStiffness(DEFAULT_STIFFNESS);
    }

    /**
     * Resolves a duration from the theme, for example {@code R.attr.motionDurationMedium2}.
     *
     * @param context a themed context
     * @param durationAttr the theme attribute holding milliseconds
     * @param fallbackMs the value to use when the theme has none
     * @return the duration in milliseconds
     */
    public static long duration(@NonNull Context context, @AttrRes int durationAttr,
            int fallbackMs) {
        Objects.requireNonNull(context, "context");
        return MotionUtils.resolveThemeDuration(context, durationAttr, fallbackMs);
    }

    /**
     * Resolves an interpolator from the theme, for example
     * {@code R.attr.motionEasingEmphasizedDecelerateInterpolator}.
     *
     * @param context a themed context
     * @param easingAttr the theme attribute holding the interpolator
     * @return the interpolator, or a decelerate interpolator when the theme has none
     */
    @NonNull
    public static TimeInterpolator interpolator(@NonNull Context context,
            @AttrRes int easingAttr) {
        Objects.requireNonNull(context, "context");
        return MotionUtils.resolveThemeInterpolator(context, easingAttr,
                new DecelerateInterpolator());
    }
}
