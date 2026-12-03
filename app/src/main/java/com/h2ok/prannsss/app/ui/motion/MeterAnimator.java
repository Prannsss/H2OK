package com.h2ok.prannsss.app.ui.motion;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.progressindicator.DeterminateDrawable;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.progressindicator.LinearProgressIndicatorSpec;
import com.h2ok.prannsss.app.R;

import java.util.Objects;

/**
 * Fills a wavy {@link LinearProgressIndicator}: the first call on a view starts from a flat empty
 * line and fills to the value, later calls glide from the current value. It uses MDC's own
 * spring-driven {@code setProgressCompat(value, true)} with the theme's default spatial spring.
 *
 * <p>The wave itself is handled by the style {@code Widget.H2OK.LinearProgress.Wavy}: the
 * amplitude is zero near empty and at 100 %, grows in as the bar fills, and the wave travels at
 * the style's {@code waveSpeed} ({@code .Still} stands still). With "Remove animations" the value
 * is set at once and the wave stops. A view that is not attached yet starts filling when it
 * attaches; detaching jumps to the end value, so recycled rows never keep a running animation.
 */
public final class MeterAnimator {

    private static final int MIN_PERCENT = 0;
    private static final int MAX_PERCENT = 100;

    private MeterAnimator() {
    }

    /**
     * Shows {@code percent}: from empty on the first call for this view, gliding on later calls.
     *
     * @param bar the meter, using the wavy style
     * @param percent 0 to 100, values outside are clamped
     */
    public static void animateTo(@NonNull LinearProgressIndicator bar, int percent) {
        Objects.requireNonNull(bar, "bar");
        State state = stateOf(bar);
        int target = clamp(percent);
        state.target = target;
        if (!Motion.animationsEnabled(bar.getContext())) {
            state.setWaveStill(true);
            state.pending = null;
            bar.setProgressCompat(target, false);
            state.shown = true;
            return;
        }
        state.setWaveStill(false);
        if (!state.shown) {
            state.shown = true;
            bar.setProgressCompat(MIN_PERCENT, false);
            if (bar.isAttachedToWindow()) {
                bar.setProgressCompat(target, true);
            } else {
                state.pending = target;
            }
        } else if (bar.isAttachedToWindow()) {
            state.pending = null;
            bar.setProgressCompat(target, true);
        } else {
            state.pending = null;
            bar.setProgressCompat(target, false);
        }
    }

    /**
     * Forgets the view's history and fills it from empty again. Use when a recycled row shows a
     * different item and should grow in rather than glide from the previous item's value.
     *
     * @param bar the meter
     * @param percent 0 to 100, values outside are clamped
     */
    public static void animateFromZero(@NonNull LinearProgressIndicator bar, int percent) {
        Objects.requireNonNull(bar, "bar");
        State state = stateOf(bar);
        state.shown = false;
        state.pending = null;
        animateTo(bar, percent);
    }

    /**
     * Shows {@code percent} at once, cancelling any fill in progress.
     *
     * @param bar the meter
     * @param percent 0 to 100, values outside are clamped
     */
    public static void setInstant(@NonNull LinearProgressIndicator bar, int percent) {
        Objects.requireNonNull(bar, "bar");
        State state = stateOf(bar);
        state.target = clamp(percent);
        state.shown = true;
        state.pending = null;
        bar.setProgressCompat(state.target, false);
    }

    private static int clamp(int percent) {
        return Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, percent));
    }

    @NonNull
    private static State stateOf(@NonNull LinearProgressIndicator bar) {
        Object tag = bar.getTag(R.id.meter_animator_state);
        if (tag instanceof State) {
            return (State) tag;
        }
        State state = new State(bar);
        bar.setTag(R.id.meter_animator_state, state);
        bar.addOnAttachStateChangeListener(state);
        DeterminateDrawable<LinearProgressIndicatorSpec> drawable = bar.getProgressDrawable();
        if (drawable != null) {
            drawable.setSpringForce(Motion.spring(bar.getContext(),
                    com.google.android.material.R.attr.motionSpringDefaultSpatial));
        }
        return state;
    }

    /** Per-view state, kept in a view tag. Also cleans up when the view detaches. */
    private static final class State implements View.OnAttachStateChangeListener {
        private final LinearProgressIndicator bar;
        private final int styleWaveSpeed;
        private int target;
        private boolean shown;
        @Nullable
        private Integer pending;
        private boolean waveStill;

        State(@NonNull LinearProgressIndicator bar) {
            this.bar = bar;
            this.styleWaveSpeed = bar.getWaveSpeed();
        }

        void setWaveStill(boolean still) {
            if (still != waveStill) {
                waveStill = still;
                bar.setWaveSpeed(still ? 0 : styleWaveSpeed);
            }
        }

        @Override
        public void onViewAttachedToWindow(@NonNull View v) {
            Integer value = pending;
            pending = null;
            if (value != null) {
                bar.setProgressCompat(value, Motion.animationsEnabled(bar.getContext()));
            }
        }

        @Override
        public void onViewDetachedFromWindow(@NonNull View v) {
            pending = null;
            if (shown) {
                // Ends any spring that is still running so a recycled row starts clean.
                bar.setProgressCompat(target, false);
            }
        }
    }
}
