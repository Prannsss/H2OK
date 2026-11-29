package com.h2ok.prannsss.app.ui.components;

import android.annotation.SuppressLint;
import android.content.Context;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import java.util.Objects;

/**
 * Adds a small spring "bounce" to a view while it is pressed: scales to 0.96 on touch down and
 * springs back to 1.0 on release or cancel. The touch is never consumed, so clicks and ripples work
 * as usual. Skipped when the system animator duration scale is 0 ("Remove animations").
 *
 * <p>Attaching replaces any {@link View.OnTouchListener} already set on the view.
 */
public final class BounceTouchHelper {

    /** Scale while pressed. */
    public static final float PRESSED_SCALE = 0.96f;
    private static final float REST_SCALE = 1f;
    private static final float DAMPING_RATIO = 0.5f;
    private static final float STIFFNESS = 1500f;

    private BounceTouchHelper() {
    }

    /**
     * Attaches the bounce to {@code view}. Safe to call more than once.
     *
     * @param view the view that should bounce when pressed
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void attach(@NonNull View view) {
        Objects.requireNonNull(view, "view");
        view.setOnTouchListener(new BounceListener(view));
    }

    /**
     * Tells whether animations should run.
     *
     * @param context any context, used to read the system setting
     * @return true unless the user turned system animations off (animator duration scale 0)
     */
    public static boolean animationsEnabled(@NonNull Context context) {
        Objects.requireNonNull(context, "context");
        float scale = Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, REST_SCALE);
        return scale != 0f;
    }

    private static final class BounceListener implements View.OnTouchListener {
        private final SpringAnimation scaleX;
        private final SpringAnimation scaleY;

        BounceListener(@NonNull View view) {
            scaleX = createSpring(view, DynamicAnimation.SCALE_X);
            scaleY = createSpring(view, DynamicAnimation.SCALE_Y);
        }

        private static SpringAnimation createSpring(View view,
                DynamicAnimation.ViewProperty property) {
            SpringAnimation animation = new SpringAnimation(view, property, REST_SCALE);
            animation.setSpring(new SpringForce(REST_SCALE)
                    .setDampingRatio(DAMPING_RATIO)
                    .setStiffness(STIFFNESS));
            return animation;
        }

        // Never consumes the event (returns false), so the view's own click handling still runs.
        @Override
        public boolean onTouch(View v, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // A non-clickable view never receives UP/CANCEL, so it would stay shrunk.
                    if (v.isClickable() && animationsEnabled(v.getContext())) {
                        animateTo(PRESSED_SCALE);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (v.getScaleX() != REST_SCALE || scaleX.isRunning()) {
                        animateTo(REST_SCALE);
                    }
                    break;
                default:
                    break;
            }
            return false;
        }

        private void animateTo(float target) {
            scaleX.animateToFinalPosition(target);
            scaleY.animateToFinalPosition(target);
        }
    }
}
