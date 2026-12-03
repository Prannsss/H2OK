package com.h2ok.prannsss.app.ui.components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.ContextThemeWrapper;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.motion.Motion;

import java.util.Objects;

/**
 * Non-clickable status tag. The tone picks a container / on-container color pair; the label is
 * always shown so status is never conveyed by color alone.
 */
public class StatusChip extends Chip {

    /** Color roles for a status tag. */
    public enum Tone {
        NEUTRAL(com.google.android.material.R.attr.colorSurfaceContainerHighest,
                com.google.android.material.R.attr.colorOnSurface),
        PRIMARY(com.google.android.material.R.attr.colorPrimaryContainer,
                com.google.android.material.R.attr.colorOnPrimaryContainer),
        SECONDARY(com.google.android.material.R.attr.colorSecondaryContainer,
                com.google.android.material.R.attr.colorOnSecondaryContainer),
        TERTIARY(com.google.android.material.R.attr.colorTertiaryContainer,
                com.google.android.material.R.attr.colorOnTertiaryContainer),
        SUCCESS(R.attr.colorSuccessContainer, R.attr.colorOnSuccessContainer),
        WARNING(R.attr.colorWarningContainer, R.attr.colorOnWarningContainer),
        ERROR(com.google.android.material.R.attr.colorErrorContainer,
                com.google.android.material.R.attr.colorOnErrorContainer);

        @AttrRes
        private final int containerAttr;
        @AttrRes
        private final int onContainerAttr;

        Tone(@AttrRes int containerAttr, @AttrRes int onContainerAttr) {
            this.containerAttr = containerAttr;
            this.onContainerAttr = onContainerAttr;
        }
    }

    private static final int DEFAULT_TONE_INDEX = 0;
    private static final int FADE_FALLBACK_MS = 200;

    private Tone tone = Tone.NEUTRAL;
    private int shownContainer;
    private int shownOnContainer;
    @Nullable
    private ValueAnimator fade;
    private int fadeContainerTarget;
    private int fadeOnContainerTarget;

    /**
     * Creates a chip with the neutral tone.
     *
     * @param context the view context
     */
    public StatusChip(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a chip from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public StatusChip(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.chipStyle);
    }

    /**
     * Creates a chip from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public StatusChip(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(new ContextThemeWrapper(context, R.style.ThemeOverlay_H2OK_StatusChip), attrs,
                defStyleAttr);
        setClickable(false);
        setFocusable(false);
        setCheckable(false);
        setCloseIconVisible(false);

        Tone initial = Tone.NEUTRAL;
        if (attrs != null) {
            TypedArray a = getContext().obtainStyledAttributes(attrs, R.styleable.StatusChip,
                    defStyleAttr, 0);
            try {
                int index = a.getInt(R.styleable.StatusChip_chipTone, DEFAULT_TONE_INDEX);
                Tone[] tones = Tone.values();
                initial = tones[Math.max(0, Math.min(tones.length - 1, index))];
            } finally {
                a.recycle();
            }
        }
        setTone(initial);
    }

    /**
     * Returns the current tone.
     *
     * @return the tone, never null
     */
    @NonNull
    public Tone getTone() {
        return tone;
    }

    /**
     * Sets the tone and recolors the chip. When the tone changes on a chip that is on screen (the
     * same bound item changed status) the colors cross-fade for a short time; a chip that is not
     * attached yet (first bind, or a recycled row bound to another item) changes at once, and so
     * does everything when system animations are off.
     *
     * @param tone the new tone
     */
    public void setTone(@NonNull Tone tone) {
        Objects.requireNonNull(tone, "tone");
        boolean animate = tone != this.tone && isAttachedToWindow() && getWidth() > 0
                && getVisibility() == VISIBLE && Motion.animationsEnabled(getContext());
        finishFade();
        this.tone = tone;
        int container = MaterialColors.getColor(this, tone.containerAttr);
        int onContainer = MaterialColors.getColor(this, tone.onContainerAttr);
        if (animate) {
            startFade(container, onContainer);
        } else {
            show(container, onContainer);
        }
    }

    /**
     * Tells whether a color cross-fade is running.
     *
     * @return true while fading
     */
    public boolean isFading() {
        return fade != null;
    }

    @Override
    protected void onDetachedFromWindow() {
        finishFade();
        super.onDetachedFromWindow();
    }

    private void show(int container, int onContainer) {
        shownContainer = container;
        shownOnContainer = onContainer;
        setChipBackgroundColor(ColorStateList.valueOf(container));
        setTextColor(onContainer);
    }

    private void startFade(int container, int onContainer) {
        int fromContainer = shownContainer;
        int fromOn = shownOnContainer;
        fadeContainerTarget = container;
        fadeOnContainerTarget = onContainer;
        ArgbEvaluator evaluator = new ArgbEvaluator();
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(Motion.duration(getContext(),
                com.google.android.material.R.attr.motionDurationShort4, FADE_FALLBACK_MS));
        animator.setInterpolator(Motion.interpolator(getContext(),
                com.google.android.material.R.attr.motionEasingStandardInterpolator));
        animator.addUpdateListener(a -> {
            float fraction = a.getAnimatedFraction();
            show((int) evaluator.evaluate(fraction, fromContainer, container),
                    (int) evaluator.evaluate(fraction, fromOn, onContainer));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (fade == animation) {
                    fade = null;
                }
            }
        });
        fade = animator;
        animator.start();
    }

    /** Stops a running fade and shows its end colors. */
    private void finishFade() {
        ValueAnimator running = fade;
        if (running != null) {
            fade = null;
            running.cancel();
            show(fadeContainerTarget, fadeOnContainerTarget);
        }
    }
}
