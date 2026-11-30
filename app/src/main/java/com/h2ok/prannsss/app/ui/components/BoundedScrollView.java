package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;

/** A scroll view that grows with its content up to a maximum height, then scrolls. */
public class BoundedScrollView extends NestedScrollView {

    private int maxHeightPx;

    /**
     * Creates a scroll view without a limit.
     *
     * @param context the view context
     */
    public BoundedScrollView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a scroll view from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public BoundedScrollView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    /**
     * Sets the tallest the view may get.
     *
     * @param maxHeight the limit in pixels; zero or less removes the limit
     */
    public void setMaxHeightPx(int maxHeight) {
        if (maxHeight != maxHeightPx) {
            maxHeightPx = maxHeight;
            requestLayout();
        }
    }

    /** Returns the limit in pixels; zero when there is none. */
    public int getMaxHeightPx() {
        return maxHeightPx;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int spec = heightMeasureSpec;
        if (maxHeightPx > 0 && MeasureSpec.getMode(spec) != MeasureSpec.EXACTLY) {
            int size = MeasureSpec.getSize(spec);
            int limit = MeasureSpec.getMode(spec) == MeasureSpec.UNSPECIFIED
                    ? maxHeightPx : Math.min(size, maxHeightPx);
            spec = View.MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST);
        }
        super.onMeasure(widthMeasureSpec, spec);
    }
}
