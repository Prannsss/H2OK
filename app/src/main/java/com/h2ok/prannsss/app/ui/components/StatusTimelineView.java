package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Vertical order-tracking timeline. Rows are rebuilt from code whenever steps are set. */
public class StatusTimelineView extends LinearLayout {

    private static final int INDICATOR_WIDTH_DP = 40;
    private static final int ROW_HORIZONTAL_PADDING_DP = 8;
    private static final int TEXT_VERTICAL_PADDING_DP = 12;
    private static final float INDICATOR_MIN_CENTER_DP = 12f;
    private static final float INDICATOR_RADIUS_DP = 11f;
    private static final float LINE_WIDTH_DP = 2f;
    private static final float CURRENT_DOT_RATIO = 0.5f;
    private static final float CHECK_SIZE_RATIO = 0.5f;
    private static final float CHECK_START_Y = 0.05f;
    private static final float CHECK_MID_X = 0.25f;
    private static final float CHECK_MID_Y = 0.7f;
    private static final float CHECK_END_Y = 0.65f;
    private static final float HALF = 0.5f;

    /** Progress of a step. */
    public enum State { DONE, CURRENT, UPCOMING }

    /** One immutable step of the timeline. */
    public static final class Step {
        @NonNull
        private final String label;
        @Nullable
        private final String time;
        @NonNull
        private final State state;

        /**
         * Creates a step.
         *
         * @param label the step name, required
         * @param time a display time such as "9:05 AM", or null when unknown
         * @param state the progress of this step, required
         */
        public Step(@NonNull String label, @Nullable String time, @NonNull State state) {
            this.label = Objects.requireNonNull(label, "label");
            this.time = time;
            this.state = Objects.requireNonNull(state, "state");
        }

        /**
         * Returns the step name.
         *
         * @return the label, never null
         */
        @NonNull
        public String getLabel() {
            return label;
        }

        /**
         * Returns the display time.
         *
         * @return the time text, or null when there is none
         */
        @Nullable
        public String getTime() {
            return time;
        }

        /**
         * Returns the progress of this step.
         *
         * @return the state, never null
         */
        @NonNull
        public State getState() {
            return state;
        }

        @Override
        public boolean equals(@Nullable Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Step)) {
                return false;
            }
            Step that = (Step) other;
            return label.equals(that.label) && Objects.equals(time, that.time)
                    && state == that.state;
        }

        @Override
        public int hashCode() {
            return Objects.hash(label, time, state);
        }

        @NonNull
        @Override
        public String toString() {
            return "Step{label=" + label + ", time=" + time + ", state=" + state + '}';
        }
    }

    private List<Step> steps = Collections.emptyList();

    /**
     * Creates an empty timeline.
     *
     * @param context the view context
     */
    public StatusTimelineView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a timeline from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public StatusTimelineView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /**
     * Creates a timeline from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public StatusTimelineView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
    }

    /**
     * Replaces all rows. The list is copied, so later changes to it have no effect.
     *
     * @param newSteps the steps in display order
     */
    public void setSteps(@NonNull List<Step> newSteps) {
        steps = List.copyOf(Objects.requireNonNull(newSteps, "newSteps"));
        removeAllViews();
        for (int i = 0; i < steps.size(); i++) {
            Step previous = i > 0 ? steps.get(i - 1) : null;
            addView(createRow(steps.get(i), i == 0, i == steps.size() - 1, previous));
        }
    }

    /**
     * Returns the current steps.
     *
     * @return an unmodifiable list, never null
     */
    @NonNull
    public List<Step> getSteps() {
        return steps;
    }

    /**
     * Returns how many steps are shown.
     *
     * @return the step count
     */
    public int getStepCount() {
        return steps.size();
    }

    private View createRow(Step step, boolean first, boolean last, @Nullable Step previous) {
        Context context = getContext();
        float density = context.getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        int pad = (int) (ROW_HORIZONTAL_PADDING_DP * density);
        row.setPadding(pad, 0, pad, 0);
        if (step.getState() == State.CURRENT) {
            row.setBackgroundResource(R.drawable.bg_timeline_current);
        }

        IndicatorView indicator = new IndicatorView(context, step.getState(), first, last,
                previous != null && previous.getState() == State.DONE);
        row.addView(indicator, new LayoutParams((int) (INDICATOR_WIDTH_DP * density), LayoutParams.MATCH_PARENT));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        int vertical = (int) (TEXT_VERTICAL_PADDING_DP * density);
        texts.setPadding(0, vertical, 0, vertical);

        TextView label = new TextView(context);
        TextViewCompat.setTextAppearance(label, step.getState() == State.UPCOMING
                ? R.style.TextAppearance_H2OK_TitleSmall
                : R.style.TextAppearance_H2OK_TitleSmall_Emphasized);
        label.setText(step.getLabel());
        label.setTextColor(resolve(labelColorAttr(step.getState())));
        texts.addView(label);

        if (step.getTime() != null) {
            TextView time = new TextView(context);
            TextViewCompat.setTextAppearance(time, R.style.TextAppearance_H2OK_BodySmall);
            time.setText(step.getTime());
            time.setTextColor(resolve(com.google.android.material.R.attr.colorOnSurfaceVariant));
            texts.addView(time);
        }
        LayoutParams textParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        textParams.gravity = Gravity.CENTER_VERTICAL;
        row.addView(texts, textParams);

        // One TalkBack stop per row, e.g. "Accepted, done, 9:05 AM".
        row.setFocusable(true);
        row.setContentDescription(describe(step));
        indicator.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        texts.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return row;
    }

    @AttrRes
    private static int labelColorAttr(State state) {
        switch (state) {
            case CURRENT:
                return com.google.android.material.R.attr.colorOnPrimaryContainer;
            case DONE:
                return com.google.android.material.R.attr.colorOnSurface;
            case UPCOMING:
                return com.google.android.material.R.attr.colorOnSurfaceVariant;
            default:
                throw new IllegalStateException("Unhandled state: " + state);
        }
    }

    @StringRes
    private static int stateText(State state) {
        switch (state) {
            case DONE:
                return R.string.timeline_state_done;
            case CURRENT:
                return R.string.timeline_state_current;
            case UPCOMING:
                return R.string.timeline_state_upcoming;
            default:
                throw new IllegalStateException("Unhandled state: " + state);
        }
    }

    private String describe(Step step) {
        String state = getContext().getString(stateText(step.getState()));
        if (step.getTime() == null) {
            return getContext().getString(R.string.timeline_row_description_no_time,
                    step.getLabel(), state);
        }
        return getContext().getString(R.string.timeline_row_description, step.getLabel(), state,
                step.getTime());
    }

    private int resolve(@AttrRes int attr) {
        return MaterialColors.getColor(this, attr);
    }

    /** Draws the circle and the connector lines of one row. */
    private static final class IndicatorView extends View {
        private final State state;
        private final boolean first;
        private final boolean last;
        private final boolean lineAboveDone;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path check = new Path();
        private final float density;
        private final int primary;
        private final int onPrimary;
        private final int muted;
        private final int outline;

        IndicatorView(Context context, State state, boolean first, boolean last,
                boolean lineAboveDone) {
            super(context);
            this.state = state;
            this.first = first;
            this.last = last;
            this.lineAboveDone = lineAboveDone;
            this.density = context.getResources().getDisplayMetrics().density;
            this.primary = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary,
                    "IndicatorView");
            this.onPrimary = MaterialColors.getColor(context,
                    com.google.android.material.R.attr.colorOnPrimary, "IndicatorView");
            this.muted = MaterialColors.getColor(context,
                    com.google.android.material.R.attr.colorOutlineVariant, "IndicatorView");
            this.outline = MaterialColors.getColor(context,
                    com.google.android.material.R.attr.colorOutline, "IndicatorView");
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float cx = getWidth() * HALF;
            float cy = Math.max(getHeight() * HALF, INDICATOR_MIN_CENTER_DP * density);
            float radius = INDICATOR_RADIUS_DP * density;
            float lineWidth = LINE_WIDTH_DP * density;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(lineWidth);
            if (!first) {
                paint.setColor(lineAboveDone ? primary : muted);
                canvas.drawLine(cx, 0, cx, cy - radius, paint);
            }
            if (!last) {
                paint.setColor(state == State.DONE ? primary : muted);
                canvas.drawLine(cx, cy + radius, cx, getHeight(), paint);
            }

            switch (state) {
                case DONE:
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(primary);
                    canvas.drawCircle(cx, cy, radius, paint);
                    drawCheck(canvas, cx, cy, radius);
                    break;
                case CURRENT:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(primary);
                    canvas.drawCircle(cx, cy, radius - lineWidth * HALF, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, radius * CURRENT_DOT_RATIO, paint);
                    break;
                case UPCOMING:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(outline);
                    canvas.drawCircle(cx, cy, radius - lineWidth * HALF, paint);
                    break;
                default:
                    throw new IllegalStateException("Unhandled state: " + state);
            }
        }

        private void drawCheck(Canvas canvas, float cx, float cy, float radius) {
            float s = radius * CHECK_SIZE_RATIO;
            check.reset();
            check.moveTo(cx - s, cy + s * CHECK_START_Y);
            check.lineTo(cx - s * CHECK_MID_X, cy + s * CHECK_MID_Y);
            check.lineTo(cx + s, cy - s * CHECK_END_Y);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(LINE_WIDTH_DP * density);
            paint.setColor(onPrimary);
            canvas.drawPath(check, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }
    }
}
