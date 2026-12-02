package com.h2ok.prannsss.app.ui.motion;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.ui.components.MoneyTextView;

import java.util.Objects;
import java.util.function.LongFunction;

/**
 * Counts a number in a {@link TextView} from the value it shows now to a new one. Money is
 * formatted with {@link PesoFormatter} on every frame, so it is always a valid peso string with
 * two decimals. The content description is set to the final value at once, so screen readers
 * never read a frame in between. The animation is cancelled when the view detaches, and with
 * "Remove animations" (or when the view is not attached) the final value is set instantly.
 *
 * <p>The caller decides when to animate (plan D3): pass {@code animate = true} for the first
 * show of a screen and for changes the user watches, {@code false} for list rows and refreshes.
 * With {@code animate = true} on a view this class has not set before, the count starts at zero.
 */
public final class CountUpAnimator {

    private CountUpAnimator() {
    }

    /**
     * Shows an amount, counting from the current value when {@code animate} is true.
     *
     * @param view the text view; a {@link MoneyTextView} uses its own counting
     * @param centavos the final amount in centavos
     * @param animate true to count, false to set the value at once
     */
    public static void animateMoney(@NonNull TextView view, long centavos, boolean animate) {
        Objects.requireNonNull(view, "view");
        if (view instanceof MoneyTextView) {
            MoneyTextView money = (MoneyTextView) view;
            boolean previous = money.isAnimateChanges();
            money.setAnimateChanges(animate);
            money.setAmount(centavos);
            money.setAnimateChanges(previous);
            return;
        }
        run(view, centavos, animate, PesoFormatter::format, PesoFormatter::format);
    }

    /**
     * Shows a whole number such as a count of orders, counting when {@code animate} is true.
     *
     * @param view the text view
     * @param count the final number
     * @param animate true to count, false to set the value at once
     */
    public static void animateCount(@NonNull TextView view, long count, boolean animate) {
        Objects.requireNonNull(view, "view");
        run(view, count, animate, Long::toString, Long::toString);
    }

    /**
     * Counts a number that sits inside a longer text, for example "{amount} owed of {limit}
     * limit". Every frame is made by {@code text}, so the surrounding words never change.
     *
     * @param view the text view
     * @param value the final amount in centavos
     * @param animate true to count, false to set the value at once
     * @param text turns an amount in centavos (final or in between) into the shown text
     * @param spoken turns the final amount into the content description
     */
    public static void animateMoneyIn(@NonNull TextView view, long value, boolean animate,
            @NonNull LongFunction<String> text, @NonNull LongFunction<String> spoken) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(spoken, "spoken");
        run(view, value, animate, text, spoken);
    }

    private static void run(@NonNull TextView view, long target, boolean animate,
            @NonNull LongFunction<String> text, @NonNull LongFunction<String> spoken) {
        State state = stateOf(view);
        state.cancel();
        long from = state.displayed;
        state.displayed = target;
        state.finalText = text.apply(target);
        view.setContentDescription(spoken.apply(target));
        if (!animate || from == target || !view.isAttachedToWindow()
                || !Motion.animationsEnabled(view.getContext())) {
            view.setText(text.apply(target));
            return;
        }
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(view.getResources().getInteger(R.integer.motion_count_up_duration));
        animator.setInterpolator(Motion.interpolator(view.getContext(),
                com.google.android.material.R.attr.motionEasingEmphasizedDecelerateInterpolator));
        animator.addUpdateListener(a -> {
            long frame = from + Math.round((target - from) * (double) a.getAnimatedFraction());
            state.displayed = frame;
            view.setText(text.apply(frame));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (state.animator == animator) {
                    state.displayed = target;
                    view.setText(text.apply(target));
                }
            }
        });
        view.setText(text.apply(from));
        state.animator = animator;
        animator.start();
    }

    /** The running count of a view, or null when none runs. Lets tests step it frame by frame. */
    @Nullable
    @VisibleForTesting
    static ValueAnimator runningAnimator(@NonNull TextView view) {
        Object tag = view.getTag(R.id.count_up_state);
        return tag instanceof State ? ((State) tag).animator : null;
    }

    @NonNull
    private static State stateOf(@NonNull TextView view) {
        Object tag = view.getTag(R.id.count_up_state);
        if (tag instanceof State) {
            return (State) tag;
        }
        State state = new State();
        view.setTag(R.id.count_up_state, state);
        view.addOnAttachStateChangeListener(state);
        return state;
    }

    /** Per-view state in a view tag; cancels the count when the view detaches. */
    private static final class State implements View.OnAttachStateChangeListener {
        private long displayed;
        private String finalText = "";
        @Nullable
        private ValueAnimator animator;

        void cancel() {
            ValueAnimator running = animator;
            animator = null;
            if (running != null) {
                running.cancel();
            }
        }

        @Override
        public void onViewAttachedToWindow(@NonNull View v) {
            // Nothing to do: counting starts from the next call.
        }

        @Override
        public void onViewDetachedFromWindow(@NonNull View v) {
            if (animator != null && v instanceof TextView) {
                cancel();
                ((TextView) v).setText(finalText);
            }
        }
    }
}
