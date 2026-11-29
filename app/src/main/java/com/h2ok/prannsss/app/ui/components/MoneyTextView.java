package com.h2ok.prannsss.app.ui.components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.textview.MaterialTextView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;

/** Text view that renders a centavo amount as pesos and can count up or down when it changes. */
public class MoneyTextView extends MaterialTextView {

    private static final long ANIMATION_MS = 400L;
    private static final String MINUS = "-";
    private static final String THOUSANDS_SEPARATOR = ",";
    private static final char DECIMAL_POINT = '.';

    private long amount;
    private boolean animateChanges;
    private long displayedAmount;
    @Nullable
    private ValueAnimator animator;

    /**
     * Creates a view showing zero pesos.
     *
     * @param context the view context
     */
    public MoneyTextView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a view from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public MoneyTextView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, android.R.attr.textViewStyle);
    }

    /**
     * Creates a view from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public MoneyTextView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        long initial = 0;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MoneyTextView,
                    defStyleAttr, 0);
            try {
                animateChanges = a.getBoolean(R.styleable.MoneyTextView_animateChanges, false);
                initial = a.getInt(R.styleable.MoneyTextView_amount, 0);
            } finally {
                a.recycle();
            }
        }
        applyAmount(initial);
    }

    /**
     * Returns the target amount (not the mid-animation value).
     *
     * @return the amount in centavos
     */
    public long getAmount() {
        return amount;
    }

    /**
     * Tells whether amount changes are animated.
     *
     * @return true when they count up or down
     */
    public boolean isAnimateChanges() {
        return animateChanges;
    }

    /**
     * Turns the count animation on or off.
     *
     * @param animateChanges true to animate amount changes
     */
    public void setAnimateChanges(boolean animateChanges) {
        this.animateChanges = animateChanges;
    }

    /**
     * Sets the amount, e.g. 234000 renders as the peso string for 2,340.
     *
     * @param centavos the amount in centavos
     */
    public void setAmount(long centavos) {
        if (animateChanges && isAttachedToWindow() && centavos != amount
                && BounceTouchHelper.animationsEnabled(getContext())) {
            animateTo(centavos);
        } else {
            cancelAnimation();
            applyAmount(centavos);
        }
    }

    private void animateTo(long target) {
        long from = displayedAmount;
        cancelAnimation();
        amount = target;
        setContentDescription(describe(target));
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(ANIMATION_MS);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            displayedAmount = from + Math.round((target - from) * (double) f);
            setText(PesoFormatter.format(displayedAmount));
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                displayedAmount = target;
                setText(PesoFormatter.format(target));
            }
        });
        animator = va;
        va.start();
    }

    private void cancelAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    private void applyAmount(long centavos) {
        amount = centavos;
        displayedAmount = centavos;
        setText(PesoFormatter.format(centavos));
        setContentDescription(describe(centavos));
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimation();
        super.onDetachedFromWindow();
        setText(PesoFormatter.format(amount));
    }

    /**
     * Spoken form without the peso sign, e.g. "2,340 pesos" or "12 pesos and 50 centavos".
     *
     * @param centavos the amount in centavos
     * @return the text for screen readers
     */
    @NonNull
    String describe(long centavos) {
        String formatted = PesoFormatter.format(centavos);
        boolean negative = formatted.startsWith(MINUS);
        String digits = formatted.replace(MINUS, "").replace(PesoFormatter.PESO_SIGN, "");
        String pesosText = digits;
        int centsPart = 0;
        int dot = digits.indexOf(DECIMAL_POINT);
        if (dot >= 0) {
            pesosText = digits.substring(0, dot);
            centsPart = Integer.parseInt(digits.substring(dot + 1));
        }
        long pesos = Long.parseLong(pesosText.replace(THOUSANDS_SEPARATOR, ""));
        int pesoQuantity = (int) Math.min(pesos, Integer.MAX_VALUE);
        String spoken;
        if (centsPart == 0) {
            spoken = getResources().getQuantityString(R.plurals.money_pesos, pesoQuantity,
                    pesosText);
        } else if (pesos == 0) {
            spoken = getResources().getQuantityString(R.plurals.money_centavos, centsPart,
                    centsPart);
        } else {
            spoken = getContext().getString(R.string.money_pesos_and_centavos,
                    getResources().getQuantityString(R.plurals.money_pesos, pesoQuantity,
                            pesosText),
                    getResources().getQuantityString(R.plurals.money_centavos, centsPart,
                            centsPart));
        }
        return negative ? getContext().getString(R.string.money_negative, spoken) : spoken;
    }
}
