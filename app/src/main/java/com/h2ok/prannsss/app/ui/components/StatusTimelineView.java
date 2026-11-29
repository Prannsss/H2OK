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
import androidx.annotation.StyleRes;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Vertical order-tracking timeline. Rows are rebuilt from code whenever steps are set. */
public class StatusTimelineView extends LinearLayout {

    /** Progress of a step. */
    public enum State { DONE, CURRENT, UPCOMING }

    /** One step of the timeline. */
    public static final class Step {
        @NonNull
        public final String label;
        @Nullable
        public final String time;
        @NonNull
        public final State state;

        public Step(@NonNull String label, @Nullable String time, @NonNull State state) {
            this.label = label;
            this.time = time;
            this.state = state;
        }
    }

    private final List<Step> steps = new ArrayList<>();

    public StatusTimelineView(@NonNull Context context) {
        this(context, null);
    }

    public StatusTimelineView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public StatusTimelineView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
    }

    /** Replaces all rows. */
    public void setSteps(@NonNull List<Step> newSteps) {
        steps.clear();
        steps.addAll(newSteps);
        removeAllViews();
        for (int i = 0; i < steps.size(); i++) {
            addView(createRow(steps.get(i), i == 0, i == steps.size() - 1, i > 0 ? steps.get(i - 1)
                    : null));
        }
    }

    @NonNull
    public List<Step> getSteps() {
        return Collections.unmodifiableList(steps);
    }

    public int getStepCount() {
        return steps.size();
    }

    private View createRow(Step step, boolean first, boolean last, @Nullable Step previous) {
        Context context = getContext();
        float density = context.getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        int pad = (int) (8 * density);
        row.setPadding(pad, 0, pad, 0);
        if (step.state == State.CURRENT) {
            row.setBackgroundResource(R.drawable.bg_timeline_current);
        }

        IndicatorView indicator = new IndicatorView(context, step.state, first, last,
                previous != null && previous.state == State.DONE);
        row.addView(indicator, new LayoutParams((int) (40 * density), LayoutParams.MATCH_PARENT));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        int vertical = (int) (12 * density);
        texts.setPadding(0, vertical, 0, vertical);

        TextView label = new TextView(context);
        TextViewCompat.setTextAppearance(label, step.state == State.UPCOMING
                ? R.style.TextAppearance_H2OK_TitleSmall
                : R.style.TextAppearance_H2OK_TitleSmall_Emphasized);
        label.setText(step.label);
        label.setTextColor(resolve(step.state == State.CURRENT
                ? com.google.android.material.R.attr.colorOnPrimaryContainer
                : step.state == State.DONE
                        ? com.google.android.material.R.attr.colorOnSurface
                        : com.google.android.material.R.attr.colorOnSurfaceVariant));
        texts.addView(label);

        if (step.time != null) {
            TextView time = new TextView(context);
            TextViewCompat.setTextAppearance(time, R.style.TextAppearance_H2OK_BodySmall);
            time.setText(step.time);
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

    private String describe(Step step) {
        int stateRes;
        switch (step.state) {
            case DONE:
                stateRes = R.string.timeline_state_done;
                break;
            case CURRENT:
                stateRes = R.string.timeline_state_current;
                break;
            default:
                stateRes = R.string.timeline_state_upcoming;
                break;
        }
        String state = getContext().getString(stateRes);
        if (step.time == null) {
            return getContext().getString(R.string.timeline_row_description_no_time, step.label,
                    state);
        }
        return getContext().getString(R.string.timeline_row_description, step.label, state,
                step.time);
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

        IndicatorView(Context context, State state, boolean first, boolean last,
                boolean lineAboveDone) {
            super(context);
            this.state = state;
            this.first = first;
            this.last = last;
            this.lineAboveDone = lineAboveDone;
            this.density = context.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = Math.max(getHeight() / 2f, 12 * density);
            float radius = 11 * density;
            int primary = MaterialColors.getColor(this,
                    androidx.appcompat.R.attr.colorPrimary);
            int muted = MaterialColors.getColor(this,
                    com.google.android.material.R.attr.colorOutlineVariant);
            int outline = MaterialColors.getColor(this,
                    com.google.android.material.R.attr.colorOutline);
            float lineWidth = 2 * density;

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
                    canvas.drawCircle(cx, cy, radius - lineWidth / 2f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, radius * 0.5f, paint);
                    break;
                default:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(outline);
                    canvas.drawCircle(cx, cy, radius - lineWidth / 2f, paint);
                    break;
            }
        }

        private void drawCheck(Canvas canvas, float cx, float cy, float radius) {
            int onPrimary = MaterialColors.getColor(this,
                    com.google.android.material.R.attr.colorOnPrimary);
            float s = radius * 0.5f;
            check.reset();
            check.moveTo(cx - s, cy + s * 0.05f);
            check.lineTo(cx - s * 0.25f, cy + s * 0.7f);
            check.lineTo(cx + s, cy - s * 0.65f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(2 * density);
            paint.setColor(onPrimary);
            canvas.drawPath(check, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }
    }
}
