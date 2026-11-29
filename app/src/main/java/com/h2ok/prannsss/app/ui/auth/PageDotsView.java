package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;

/** Page indicator: small dots with a longer pill for the current page. Not interactive. */
public class PageDotsView extends View {

    private static final float DOT_DP = 8f;
    private static final float ACTIVE_WIDTH_DP = 24f;
    private static final float GAP_DP = 8f;
    private static final float HEIGHT_DP = 16f;

    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private int count;
    private int selected;

    /**
     * Creates the view from XML.
     *
     * @param context the context
     * @param attrs the attributes
     */
    public PageDotsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        activePaint.setColor(MaterialColors.getColor(this,
                androidx.appcompat.R.attr.colorPrimary));
        inactivePaint.setColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorOutlineVariant));
    }

    /**
     * Sets the number of pages and the current one.
     *
     * @param count total pages
     * @param selected zero-based current page
     */
    public void setPages(int count, int selected) {
        this.count = Math.max(0, count);
        this.selected = selected;
        setContentDescription(getContext().getString(R.string.auth_page_indicator,
                selected + 1, this.count));
        requestLayout();
        invalidate();
    }

    /**
     * Sets the current page.
     *
     * @param selected zero-based page
     */
    public void setSelected(int selected) {
        setPages(count, selected);
    }

    private float contentWidth() {
        if (count == 0) {
            return 0f;
        }
        return (ACTIVE_WIDTH_DP + (count - 1) * DOT_DP + (count - 1) * GAP_DP) * density;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(resolveSize((int) Math.ceil(contentWidth()), widthMeasureSpec),
                resolveSize((int) Math.ceil(HEIGHT_DP * density), heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float x = (getWidth() - contentWidth()) / 2f;
        float dot = DOT_DP * density;
        float top = (getHeight() - dot) / 2f;
        for (int i = 0; i < count; i++) {
            boolean active = i == selected;
            float width = active ? ACTIVE_WIDTH_DP * density : dot;
            rect.set(x, top, x + width, top + dot);
            canvas.drawRoundRect(rect, dot / 2f, dot / 2f, active ? activePaint : inactivePaint);
            x += width + GAP_DP * density;
        }
    }
}
