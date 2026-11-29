package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationAppearance;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationStyle;

import java.util.Objects;

/**
 * A small drawing of a phone screen with the bottom navigation in a given appearance. Purely
 * decorative: it only illustrates the choice made on the Appearance screen.
 */
public class NavigationPreviewView extends View {

    private static final int ITEM_COUNT = 4;
    private static final float HEIGHT_DP = 168f;
    private static final float SCREEN_CORNER_DP = 20f;
    private static final float BAR_LABELED_DP = 46f;
    private static final float BAR_UNLABELED_DP = 34f;
    private static final float COMPACT_CORNER_DP = 14f;
    private static final float FLOAT_MARGIN_DP = 14f;
    private static final float ICON_DP = 10f;
    private static final float LABEL_WIDTH_DP = 16f;
    private static final float LABEL_HEIGHT_DP = 3f;
    private static final float STROKE_DP = 1f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final float density;

    private NavigationAppearance appearance = NavigationAppearance.DEFAULT;

    /** Creates the view from code. */
    public NavigationPreviewView(@NonNull Context context) {
        this(context, null);
    }

    /** Creates the view from XML. */
    public NavigationPreviewView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * Sets the appearance to draw.
     *
     * @param newAppearance the style and label choice, not null
     */
    public void setAppearance(@NonNull NavigationAppearance newAppearance) {
        appearance = Objects.requireNonNull(newAppearance, "newAppearance");
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Math.round(HEIGHT_DP * density));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        float screenCorner = SCREEN_CORNER_DP * density;
        float stroke = STROKE_DP * density;

        // Screen: surface fill with a thin outline, clipping everything inside it.
        rect.set(stroke / 2f, stroke / 2f, width - stroke / 2f, height - stroke / 2f);
        fill(com.google.android.material.R.attr.colorSurface);
        canvas.drawRoundRect(rect, screenCorner, screenCorner, paint);
        clip.reset();
        clip.addRoundRect(rect, screenCorner, screenCorner, Path.Direction.CW);
        int saved = canvas.save();
        canvas.clipPath(clip);

        drawContentPlaceholders(canvas, width);
        drawBar(canvas, width, height);
        canvas.restoreToCount(saved);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(color(com.google.android.material.R.attr.colorOutlineVariant));
        canvas.drawRoundRect(rect, screenCorner, screenCorner, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawContentPlaceholders(Canvas canvas, float width) {
        float margin = 14f * density;
        float corner = 8f * density;
        fill(com.google.android.material.R.attr.colorSurfaceContainerHighest);
        rect.set(margin, 14f * density, width * 0.55f, 24f * density);
        canvas.drawRoundRect(rect, corner, corner, paint);
        fill(com.google.android.material.R.attr.colorSurfaceContainer);
        rect.set(margin, 34f * density, width - margin, 78f * density);
        canvas.drawRoundRect(rect, 12f * density, 12f * density, paint);
        rect.set(margin, 86f * density, width - margin, 112f * density);
        canvas.drawRoundRect(rect, 12f * density, 12f * density, paint);
    }

    private void drawBar(Canvas canvas, float width, float height) {
        boolean isFloat = appearance.getStyle() == NavigationStyle.FLOAT;
        float barHeight = (appearance.isShowLabels() ? BAR_LABELED_DP : BAR_UNLABELED_DP) * density;
        float side = isFloat ? FLOAT_MARGIN_DP * density : 0f;
        float bottomGap = isFloat ? FLOAT_MARGIN_DP * density * 0.7f : 0f;
        rect.set(side, height - bottomGap - barHeight, width - side, height - bottomGap);

        float barLeft = rect.left;
        float barTop = rect.top;
        float barWidth = rect.width();
        if (isFloat) {
            fill(com.google.android.material.R.attr.colorSurfaceContainerHigh);
            canvas.drawRoundRect(rect, barHeight / 2f, barHeight / 2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(STROKE_DP * density);
            paint.setColor(color(com.google.android.material.R.attr.colorOutlineVariant));
            canvas.drawRoundRect(rect, barHeight / 2f, barHeight / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        } else {
            fill(com.google.android.material.R.attr.colorSurfaceContainer);
            float corner = COMPACT_CORNER_DP * density;
            // Extend below the screen so only the top corners are rounded.
            rect.bottom = height + corner;
            canvas.drawRoundRect(rect, corner, corner, paint);
        }
        drawItems(canvas, barLeft, barTop, barWidth, barHeight);
    }

    private void drawItems(Canvas canvas, float left, float top, float barWidth, float barHeight) {
        boolean labels = appearance.isShowLabels();
        float slot = barWidth / ITEM_COUNT;
        float icon = ICON_DP * density;
        float indicatorHeight = labels ? 16f * density : 20f * density;
        float indicatorWidth = 28f * density;
        float groupHeight = labels ? indicatorHeight + 2f * density + LABEL_HEIGHT_DP * density
                : indicatorHeight;
        float groupTop = top + (barHeight - groupHeight) / 2f;
        for (int i = 0; i < ITEM_COUNT; i++) {
            float centerX = left + slot * (i + 0.5f);
            boolean selected = i == 0;
            if (selected) {
                fill(com.google.android.material.R.attr.colorSecondaryContainer);
                rect.set(centerX - indicatorWidth / 2f, groupTop,
                        centerX + indicatorWidth / 2f, groupTop + indicatorHeight);
                canvas.drawRoundRect(rect, indicatorHeight / 2f, indicatorHeight / 2f, paint);
            }
            fill(selected ? com.google.android.material.R.attr.colorOnSecondaryContainer
                    : com.google.android.material.R.attr.colorOnSurfaceVariant);
            float iconCenterY = groupTop + indicatorHeight / 2f;
            rect.set(centerX - icon / 2f, iconCenterY - icon / 2f,
                    centerX + icon / 2f, iconCenterY + icon / 2f);
            canvas.drawRoundRect(rect, 3f * density, 3f * density, paint);
            if (labels) {
                float labelTop = groupTop + indicatorHeight + 2f * density;
                float labelHalf = LABEL_WIDTH_DP * density / 2f;
                fill(selected ? com.google.android.material.R.attr.colorOnSurface
                        : com.google.android.material.R.attr.colorOnSurfaceVariant);
                rect.set(centerX - labelHalf, labelTop,
                        centerX + labelHalf, labelTop + LABEL_HEIGHT_DP * density);
                canvas.drawRoundRect(rect, LABEL_HEIGHT_DP * density, LABEL_HEIGHT_DP * density,
                        paint);
            }
        }
    }

    private void fill(@AttrRes int attr) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color(attr));
    }

    private int color(@AttrRes int attr) {
        return MaterialColors.getColor(this, attr);
    }
}
