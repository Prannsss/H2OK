package com.h2ok.prannsss.app.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import androidx.annotation.MenuRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationAppearance;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationStyle;

import java.util.Objects;

/**
 * The app's bottom navigation: a Material bottom navigation inside a shaped container that can be
 * drawn in two styles.
 *
 * <ul>
 *   <li>{@link NavigationStyle#COMPACT}: full width, attached to the bottom edge, large rounded
 *       top corners, flat bottom. The background runs under the gesture area.</li>
 *   <li>{@link NavigationStyle#FLOAT}: a fully rounded pill with side margins and a bottom margin,
 *       a raised surface color and a soft shadow.</li>
 * </ul>
 *
 * <p>Both styles take part in the parent's layout (the bar is never drawn over content), so a
 * vertical parent that puts this view under its content keeps that content visible. The style is
 * one animated number, {@code floatProgress} (0 is compact, 1 is float); margins, padding, corner
 * radii, color and shadow are all derived from it. Item names can be switched off, in which case
 * every item still gets a content description and tooltip from its title.
 *
 * <p>The host passes the system bottom inset with {@link #setBottomSystemInset(int)}.
 */
public class PillNavigationBar extends FrameLayout {

    private static final long ANIMATION_MS = 280L;
    private static final float FULL_PROGRESS = 1f;

    private final BottomNavigationView items;
    private final MaterialShapeDrawable background = new MaterialShapeDrawable();
    private final int compactColor;
    private final int floatColor;
    private final float compactTopCornerPx;
    /** Share of the float margin kept free above the pill (16dp margin gives an 8dp gap). */
    private static final float FLOAT_TOP_GAP_RATIO = 0.5f;

    private final float floatMarginPx;
    private final float floatElevationPx;

    private NavigationAppearance appearance;
    private float floatProgress;
    private int bottomSystemInset;
    private boolean suppressed;
    @Nullable
    private ValueAnimator styleAnimator;

    /** Creates the bar from code. */
    public PillNavigationBar(@NonNull Context context) {
        this(context, null);
    }

    /** Creates the bar from XML. */
    public PillNavigationBar(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /** Creates the bar from XML with a default style attribute. */
    public PillNavigationBar(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        LayoutInflater.from(context).inflate(R.layout.view_pill_navigation, this);
        items = findViewById(R.id.pillNavigationItems);
        // The Material bar paints its own background; this container supplies the shaped one.
        items.setBackground(null);
        items.setElevation(0f);

        compactColor = MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurfaceContainer);
        floatColor = MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurfaceContainerHigh);
        compactTopCornerPx = resolveCompactTopCorner(context);
        floatMarginPx = getResources().getDimension(R.dimen.nav_float_margin);
        floatElevationPx = getResources().getDimension(R.dimen.nav_float_elevation);

        background.setShadowCompatibilityMode(MaterialShapeDrawable.SHADOW_COMPAT_MODE_NEVER);
        background.setFillColor(ColorStateList.valueOf(compactColor));
        setBackground(background);
        setClipChildren(false);
        setClipToPadding(false);

        try (TypedArray array = context.obtainStyledAttributes(attrs, R.styleable.PillNavigationBar)) {
            int menuRes = array.getResourceId(R.styleable.PillNavigationBar_pillMenu, 0);
            if (menuRes != 0) {
                setMenu(menuRes);
            }
        }
        applyProgress();
    }

    /** The inner Material navigation, for wiring to a NavController and for item selection. */
    @NonNull
    public NavigationBarView getNavigationView() {
        return items;
    }

    /**
     * Hides the bar for a focused task (such as checkout) until released, even when other code asks
     * for it to be shown, for example after the keyboard closes.
     *
     * @param suppress true to keep the bar hidden
     */
    public void setSuppressed(boolean suppress) {
        suppressed = suppress;
        super.setVisibility(suppress ? GONE : VISIBLE);
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(suppressed ? GONE : visibility);
    }

    /**
     * Fills the bar with the items of a menu resource and gives each item a content description
     * and tooltip from its title.
     *
     * @param menuRes the menu resource
     */
    public void setMenu(@MenuRes int menuRes) {
        items.getMenu().clear();
        items.inflateMenu(menuRes);
        Menu menu = items.getMenu();
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            item.setContentDescription(item.getTitle());
            item.setTooltipText(item.getTitle());
        }
    }

    /**
     * Sets the system bottom inset (gesture or navigation bar height). Compact pads its content
     * by it; Float keeps it as extra bottom margin so the pill clears the bar.
     *
     * @param insetPx the inset in pixels, not negative
     */
    public void setBottomSystemInset(int insetPx) {
        if (insetPx < 0) {
            throw new IllegalArgumentException("insetPx must not be negative: " + insetPx);
        }
        bottomSystemInset = insetPx;
        applyProgress();
    }

    /** Shows the appearance, animating when the bar is already on screen. */
    public void setAppearance(@NonNull NavigationAppearance newAppearance) {
        setAppearance(newAppearance, appearance != null && isLaidOut());
    }

    /**
     * Shows the appearance.
     *
     * @param newAppearance the style and label choice, not null
     * @param animate true to animate the change
     */
    public void setAppearance(@NonNull NavigationAppearance newAppearance, boolean animate) {
        Objects.requireNonNull(newAppearance, "newAppearance");
        NavigationAppearance previous = appearance;
        appearance = newAppearance;
        boolean labelsChanged = previous == null
                || previous.isShowLabels() != newAppearance.isShowLabels();
        boolean styleChanged = previous == null || previous.getStyle() != newAppearance.getStyle();
        if (labelsChanged) {
            applyLabels(newAppearance.isShowLabels(), animate && previous != null);
        }
        if (styleChanged) {
            moveToStyle(newAppearance.getStyle(), animate && previous != null);
        }
    }

    private void applyLabels(boolean showLabels, boolean animate) {
        if (animate && getParent() instanceof ViewGroup) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(ANIMATION_MS);
            TransitionManager.beginDelayedTransition((ViewGroup) getParent(), transition);
        }
        items.setLabelVisibilityMode(showLabels
                ? NavigationBarView.LABEL_VISIBILITY_LABELED
                : NavigationBarView.LABEL_VISIBILITY_UNLABELED);
    }

    private void moveToStyle(NavigationStyle style, boolean animate) {
        if (styleAnimator != null) {
            styleAnimator.cancel();
            styleAnimator = null;
        }
        float target = style == NavigationStyle.FLOAT ? FULL_PROGRESS : 0f;
        if (!animate) {
            floatProgress = target;
            applyProgress();
            return;
        }
        ValueAnimator animator = ValueAnimator.ofFloat(floatProgress, target);
        animator.setDuration(ANIMATION_MS);
        animator.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        animator.addUpdateListener(a -> {
            floatProgress = (float) a.getAnimatedValue();
            applyProgress();
        });
        styleAnimator = animator;
        animator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateShape();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        applyProgress();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (styleAnimator != null) {
            styleAnimator.cancel();
            styleAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    /** Derives margins, padding, shape, color and shadow from the current progress. */
    private void applyProgress() {
        int sideMargin = Math.round(floatMarginPx * floatProgress);
        // Float leaves a small gap above the pill so content never touches it.
        int topMargin = Math.round(floatMarginPx * FLOAT_TOP_GAP_RATIO * floatProgress);
        int bottomMargin = Math.round((floatMarginPx + bottomSystemInset) * floatProgress);
        int bottomPadding = Math.round(bottomSystemInset * (FULL_PROGRESS - floatProgress));
        if (getPaddingBottom() != bottomPadding) {
            setPadding(0, 0, 0, bottomPadding);
        }
        ViewGroup.LayoutParams params = getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) params;
            if (margins.leftMargin != sideMargin || margins.rightMargin != sideMargin
                    || margins.topMargin != topMargin || margins.bottomMargin != bottomMargin) {
                margins.setMargins(sideMargin, topMargin, sideMargin, bottomMargin);
                setLayoutParams(margins);
            }
        }
        background.setFillColor(ColorStateList.valueOf(
                MaterialColors.layer(compactColor, floatColor, floatProgress)));
        setElevation(floatElevationPx * floatProgress);
        updateShape();
    }

    private void updateShape() {
        float halfHeight = getHeight() / 2f;
        float top = lerp(compactTopCornerPx, halfHeight, floatProgress);
        float bottom = lerp(0f, halfHeight, floatProgress);
        top = Math.min(top, halfHeight);
        bottom = Math.min(bottom, halfHeight);
        background.setShapeAppearanceModel(ShapeAppearanceModel.builder()
                .setTopLeftCornerSize(top)
                .setTopRightCornerSize(top)
                .setBottomLeftCornerSize(bottom)
                .setBottomRightCornerSize(bottom)
                .build());
    }

    private static float lerp(float from, float to, float fraction) {
        return from + (to - from) * fraction;
    }

    private static float resolveCompactTopCorner(Context context) {
        TypedValue value = new TypedValue();
        if (!context.getTheme().resolveAttribute(R.attr.shapeAppearanceNavigationCompact, value, true)) {
            throw new IllegalStateException("Theme must define shapeAppearanceNavigationCompact");
        }
        ShapeAppearanceModel model = ShapeAppearanceModel
                .builder(context, value.resourceId, 0).build();
        return model.getTopLeftCornerSize().getCornerSize(new RectF());
    }
}
