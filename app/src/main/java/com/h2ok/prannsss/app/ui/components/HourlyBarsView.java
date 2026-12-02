package com.h2ok.prannsss.app.ui.components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.ui.common.MaterialAttrs;
import com.h2ok.prannsss.app.ui.motion.Motion;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A small bar chart of one value per hour of the day. It shows the hours from a first to a last
 * hour, highlights one hour (the current hour) and thins out the hour labels so they never overlap,
 * also with a large font. It describes itself for screen readers, for example "Sales by hour,
 * busiest 9 AM, ₱1,250.00". Colors come from the theme.
 *
 * <p>The bars grow from the baseline the first time data arrives and glide to their new heights
 * when the data changes later. An identical refresh does not move anything. With "Remove
 * animations" the bars are set at once, and a running animation is ended when the view detaches.
 */
public class HourlyBarsView extends View {

    /** Hours in a day. */
    public static final int HOURS_PER_DAY = 24;

    private static final int DEFAULT_FIRST_HOUR = 6;
    private static final int DEFAULT_LAST_HOUR = 21;
    private static final float CHART_HEIGHT_DP = 96f;
    private static final float LABEL_GAP_DP = 6f;
    private static final float MIN_BAR_DP = 3f;
    private static final float BAR_FILL = 0.62f;
    private static final float BAR_RADIUS_DP = 3f;
    private static final int DIM_ALPHA = 150;
    private static final int WIDEST_LABEL_HOUR = 12;
    private static final DateTimeFormatter HOUR_LABEL =
            DateTimeFormatter.ofPattern("h a", Locale.ENGLISH);

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private final float chartHeight;
    private final float labelGap;
    private final float minBar;
    private final float barRadius;

    private List<Long> totals = new ArrayList<>(HOURS_PER_DAY);
    private int firstHour = DEFAULT_FIRST_HOUR;
    private int lastHour = DEFAULT_LAST_HOUR;
    private int highlightHour = -1;

    /** Bar heights as a share of the chart height, per hour: what is drawn, where it comes from and goes to. */
    private final float[] shownShare = new float[HOURS_PER_DAY];
    private final float[] fromShare = new float[HOURS_PER_DAY];
    private float[] targetShare = new float[HOURS_PER_DAY];
    private boolean hasData;
    private boolean growPending;
    @Nullable
    private ValueAnimator animator;

    /**
     * Creates the chart in code.
     *
     * @param context the view context
     */
    public HourlyBarsView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the chart from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public HourlyBarsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = context.getResources().getDisplayMetrics().density;
        chartHeight = CHART_HEIGHT_DP * density;
        labelGap = LABEL_GAP_DP * density;
        minBar = MIN_BAR_DP * density;
        barRadius = BAR_RADIUS_DP * density;
        labelPaint.setTextSize(labelTextSize(context));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < HOURS_PER_DAY; i++) {
            totals.add(0L);
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        describe();
    }

    private static float labelTextSize(Context context) {
        TypedArray a = context.obtainStyledAttributes(R.style.TextAppearance_H2OK_LabelSmall,
                new int[] {android.R.attr.textSize});
        try {
            return a.getDimension(0, 11f * context.getResources().getDisplayMetrics().scaledDensity);
        } finally {
            a.recycle();
        }
    }

    /**
     * Sets what the chart shows.
     *
     * @param hourlyTotals 24 amounts in centavos, one per hour from midnight, required
     * @param first the first hour to show, 0 to 23
     * @param last the last hour to show, from {@code first} to 23
     * @param currentHour the hour to highlight, or -1 for none
     */
    public void setData(@NonNull List<Long> hourlyTotals, int first, int last, int currentHour) {
        Objects.requireNonNull(hourlyTotals, "hourlyTotals");
        if (hourlyTotals.size() != HOURS_PER_DAY) {
            throw new IllegalArgumentException("Expected 24 hourly totals but got " + hourlyTotals.size());
        }
        if (first < 0 || last >= HOURS_PER_DAY || first > last) {
            throw new IllegalArgumentException("Invalid hour range " + first + " to " + last);
        }
        this.totals = List.copyOf(hourlyTotals);
        this.firstHour = first;
        this.lastHour = last;
        this.highlightHour = currentHour;
        moveBarsToTotals();
        describe();
        requestLayout();
        invalidate();
    }

    private void moveBarsToTotals() {
        float[] next = shares();
        boolean unchanged = hasData && Arrays.equals(next, targetShare);
        boolean first = !hasData;
        hasData = true;
        if (unchanged) {
            return;
        }
        // A running animation is left where it is, so a newer value glides on from the current height.
        ValueAnimator running = animator;
        animator = null;
        growPending = false;
        if (running != null) {
            running.cancel();
        }
        targetShare = next;
        if (!Motion.animationsEnabled(getContext()) || (!first && !isAttachedToWindow())) {
            System.arraycopy(targetShare, 0, shownShare, 0, HOURS_PER_DAY);
        } else if (isAttachedToWindow()) {
            startAnimation();
        } else {
            // The first data arrived before the chart is on screen: grow when it attaches.
            growPending = true;
        }
    }

    private float[] shares() {
        long max = 1L;
        for (int hour = firstHour; hour <= lastHour; hour++) {
            max = Math.max(max, totals.get(hour));
        }
        float[] result = new float[HOURS_PER_DAY];
        for (int hour = firstHour; hour <= lastHour; hour++) {
            long total = totals.get(hour);
            result[hour] = total <= 0L ? 0f : (float) total / max;
        }
        return result;
    }

    private void startAnimation() {
        growPending = false;
        System.arraycopy(shownShare, 0, fromShare, 0, HOURS_PER_DAY);
        if (Arrays.equals(fromShare, targetShare)) {
            return;
        }
        ValueAnimator running = ValueAnimator.ofFloat(0f, 1f);
        running.setDuration(getResources().getInteger(R.integer.motion_chart_grow_duration));
        running.setInterpolator(Motion.interpolator(getContext(),
                com.google.android.material.R.attr.motionEasingEmphasizedInterpolator));
        running.addUpdateListener(a -> {
            float fraction = (float) a.getAnimatedValue();
            for (int hour = 0; hour < HOURS_PER_DAY; hour++) {
                shownShare[hour] = fromShare[hour] + (targetShare[hour] - fromShare[hour]) * fraction;
            }
            invalidate();
        });
        running.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (animator == running) {
                    animator = null;
                    System.arraycopy(targetShare, 0, shownShare, 0, HOURS_PER_DAY);
                    invalidate();
                }
            }
        });
        animator = running;
        running.start();
    }

    /** Stops a running animation and shows the end state. */
    private void endAnimation() {
        ValueAnimator running = animator;
        animator = null;
        growPending = false;
        if (running != null) {
            running.cancel();
        }
        System.arraycopy(targetShare, 0, shownShare, 0, HOURS_PER_DAY);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (growPending) {
            if (Motion.animationsEnabled(getContext())) {
                startAnimation();
            } else {
                endAnimation();
                invalidate();
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        boolean wasRunning = animator != null;
        endAnimation();
        if (wasRunning) {
            invalidate();
        }
        super.onDetachedFromWindow();
    }

    /** The height of an hour's bar as a share of the chart height, as drawn right now. */
    @VisibleForTesting
    float drawnShare(int hour) {
        return shownShare[hour];
    }

    /** The running grow or glide, or null when the bars are at rest. */
    @Nullable
    @VisibleForTesting
    ValueAnimator runningAnimator() {
        return animator;
    }

    /**
     * Returns the hour with the highest total, the earliest on a tie.
     *
     * @return the hour 0 to 23, or -1 when nothing was sold in the shown hours
     */
    public int busiestHour() {
        int best = -1;
        long max = 0L;
        for (int hour = firstHour; hour <= lastHour; hour++) {
            if (totals.get(hour) > max) {
                max = totals.get(hour);
                best = hour;
            }
        }
        return best;
    }

    private void describe() {
        int best = busiestHour();
        if (best < 0) {
            setContentDescription(getContext().getString(R.string.dashboard_chart_description_none));
            return;
        }
        setContentDescription(getContext().getString(R.string.dashboard_chart_description,
                hourText(best), PesoFormatter.format(totals.get(best))));
    }

    private static String hourText(int hour) {
        return HOUR_LABEL.format(LocalTime.of(hour, 0));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Paint.FontMetrics metrics = labelPaint.getFontMetrics();
        float wanted = chartHeight + labelGap + (metrics.descent - metrics.ascent)
                + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                resolveSize((int) Math.ceil(wanted), heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int count = lastHour - firstHour + 1;
        float left = getPaddingLeft();
        float slot = (getWidth() - left - getPaddingRight()) / (float) count;
        float barWidth = slot * BAR_FILL;
        float baseline = getPaddingTop() + chartHeight;
        long max = 1L;
        for (int hour = firstHour; hour <= lastHour; hour++) {
            max = Math.max(max, totals.get(hour));
        }
        @ColorInt int primary = MaterialColors.getColor(this, MaterialAttrs.PRIMARY);
        @ColorInt int empty = MaterialColors.getColor(this, MaterialAttrs.OUTLINE_VARIANT);
        for (int hour = firstHour; hour <= lastHour; hour++) {
            float centerX = left + slot * (hour - firstHour + 0.5f);
            long total = totals.get(hour);
            float height = total <= 0L ? minBar : Math.max(minBar, animator != null
                    ? chartHeight * shownShare[hour] : chartHeight * total / max);
            if (total <= 0L) {
                barPaint.setColor(empty);
            } else {
                barPaint.setColor(primary);
                barPaint.setAlpha(hour == highlightHour ? 255 : DIM_ALPHA);
            }
            bar.set(centerX - barWidth / 2f, baseline - height, centerX + barWidth / 2f, baseline);
            canvas.drawRoundRect(bar, barRadius, barRadius, barPaint);
            if (hour == highlightHour) {
                barPaint.setColor(primary);
                canvas.drawCircle(centerX, baseline + labelGap / 2f, labelGap / 4f, barPaint);
            }
        }
        drawLabels(canvas, left, slot, baseline);
    }

    private void drawLabels(Canvas canvas, float left, float slot, float baseline) {
        labelPaint.setColor(MaterialColors.getColor(this, MaterialAttrs.ON_SURFACE_VARIANT));
        float widest = labelPaint.measureText(hourText(WIDEST_LABEL_HOUR));
        int step = Math.max(1, (int) Math.ceil((widest + labelGap) / slot));
        float y = baseline + labelGap - labelPaint.getFontMetrics().ascent;
        float previousEnd = Float.NEGATIVE_INFINITY;
        for (int hour = firstHour; hour <= lastHour; hour += step) {
            String text = hourText(hour);
            float half = labelPaint.measureText(text) / 2f;
            float centerX = left + slot * (hour - firstHour + 0.5f);
            centerX = Math.max(half, Math.min(getWidth() - half, centerX));
            if (centerX - half < previousEnd + labelGap) {
                continue;
            }
            canvas.drawText(text, centerX, y, labelPaint);
            previousEnd = centerX + half;
        }
    }
}
