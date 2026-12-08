package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import androidx.annotation.MenuRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.RelativeCornerSize;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationAppearance;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationStyle;
import com.h2ok.prannsss.app.ui.motion.Motion;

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
 * <p>Motion: the active pill indicator is drawn by this view (the Material one is made
 * transparent) and glides to the selected item on the theme's fast spatial spring with a slight
 * stretch; the Compact to Float switch and hiding or showing the bar run on the default spatial
 * spring. With "Remove animations" every change jumps to its end state. Springs stop when the
 * view detaches and jump to their end state.
 *
 * <p>The host passes the system bottom inset with {@link #setBottomSystemInset(int)}.
 */
public class PillNavigationBar extends FrameLayout {

    private static final float FULL_PROGRESS = 1f;
    private static final float NO_PROGRESS = 0f;
    /** How much wider the indicator gets at the start of a move (a slight stretch). */
    private static final float INDICATOR_STRETCH = 0.12f;
    private static final int LABEL_FALLBACK_MS = 300;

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
    private float hideProgress;
    private int laidOutHeight;
    private boolean slidingOut;
    @Nullable
    private SpringAnimation styleSpring;
    @Nullable
    private SpringAnimation hideSpring;
    @Nullable
    private SpringAnimation indicatorSpring;

    private final View indicator;
    private final Rect indicatorTarget = new Rect();
    @Nullable
    private View indicatorItem;
    private boolean indicatorPlaced;
    private int indicatorLeft;
    /** Where the indicator was last laid out, to skip work when nothing moved. */
    private final Rect placedTarget = new Rect();
    /** Counts the times the indicator was laid out again, for tests. */
    private int indicatorLayoutPasses;
    private int lastFillColor;
    private boolean fillColorApplied;
    private float lastShapeTop = -1f;
    private float lastShapeBottom = -1f;
    private final ViewTreeObserver.OnPreDrawListener indicatorSync = () -> {
        // Runs before every frame of the window, so it must be nearly free when nothing changed:
        // the rest of the work happens in onLayout, which is called after every layout pass.
        if (selectionMayHaveChanged()) {
            syncIndicator();
        }
        return true;
    };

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

        // The sliding indicator copies the Material one's color and shape, then hides it.
        indicator = new View(context);
        MaterialShapeDrawable indicatorDrawable = new MaterialShapeDrawable(
                resolveIndicatorShape(items));
        ColorStateList indicatorColor = items.getItemActiveIndicatorColor();
        indicatorDrawable.setFillColor(indicatorColor != null ? indicatorColor
                : ColorStateList.valueOf(MaterialColors.getColor(this,
                        com.google.android.material.R.attr.colorSecondaryContainer)));
        indicator.setBackground(indicatorDrawable);
        indicator.setVisibility(INVISIBLE);
        items.setItemActiveIndicatorColor(ColorStateList.valueOf(Color.TRANSPARENT));
        addView(indicator, 0, new FrameLayout.LayoutParams(0, 0));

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

    /** The sliding active indicator, for tests. */
    @NonNull
    @VisibleForTesting
    View getActiveIndicatorView() {
        return indicator;
    }

    /** Where the indicator is drawn: its laid-out left plus the spring offset, for tests. */
    @VisibleForTesting
    float getIndicatorVisualLeft() {
        return indicator.getLeft() + indicator.getTranslationX();
    }

    /** How many times the indicator was laid out, for tests that check an idle frame is free. */
    @VisibleForTesting
    int getIndicatorLayoutPasses() {
        return indicatorLayoutPasses;
    }

    /** How far the bar has slid out for hiding, 0 (shown) to 1 (gone), for tests. */
    @VisibleForTesting
    float getHideProgress() {
        return hideProgress;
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
        boolean changed = suppressed != suppress;
        suppressed = suppress;
        float target = suppress ? FULL_PROGRESS : NO_PROGRESS;
        if (!changed || !motionAllowed() || getHeight() == 0) {
            stopHideSpring();
            hideProgress = target;
            slidingOut = false;
            applyProgress();
            super.setVisibility(suppress ? GONE : VISIBLE);
            return;
        }
        // Hiding keeps the bar in the layout until it has slid out; showing starts hidden.
        super.setVisibility(VISIBLE);
        slidingOut = suppress;
        hideSpring = glide(hideSpring, hideProgress, target, value -> {
            hideProgress = clamp01(value);
            applyProgress();
        }, () -> {
            hideProgress = target;
            slidingOut = false;
            applyProgress();
            if (suppressed) {
                super.setVisibility(GONE);
            }
        }, com.google.android.material.R.attr.motionSpringDefaultSpatial,
                DynamicAnimation.MIN_VISIBLE_CHANGE_SCALE);
    }

    @Override
    public void setVisibility(int visibility) {
        if (suppressed) {
            // While the bar slides out it stays visible; the end of the slide hides it.
            if (!slidingOut) {
                super.setVisibility(GONE);
            }
            return;
        }
        super.setVisibility(visibility);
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
        if (animate && Motion.animationsEnabled(getContext()) && getParent() instanceof ViewGroup) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(Motion.duration(getContext(),
                    com.google.android.material.R.attr.motionDurationMedium2, LABEL_FALLBACK_MS));
            transition.setInterpolator(Motion.interpolator(getContext(),
                    com.google.android.material.R.attr.motionEasingEmphasizedInterpolator));
            TransitionManager.beginDelayedTransition((ViewGroup) getParent(), transition);
        }
        items.setLabelVisibilityMode(showLabels
                ? NavigationBarView.LABEL_VISIBILITY_LABELED
                : NavigationBarView.LABEL_VISIBILITY_UNLABELED);
    }

    private void moveToStyle(NavigationStyle style, boolean animate) {
        stopSpring(styleSpring);
        styleSpring = null;
        float target = style == NavigationStyle.FLOAT ? FULL_PROGRESS : NO_PROGRESS;
        if (!animate || !motionAllowed()) {
            floatProgress = target;
            applyProgress();
            return;
        }
        styleSpring = glide(styleSpring, floatProgress, target, value -> {
            floatProgress = clamp01(value);
            applyProgress();
        }, () -> {
            floatProgress = target;
            applyProgress();
        }, com.google.android.material.R.attr.motionSpringDefaultSpatial,
                DynamicAnimation.MIN_VISIBLE_CHANGE_SCALE);
    }

    private boolean motionAllowed() {
        return isAttachedToWindow() && isLaidOut() && Motion.animationsEnabled(getContext());
    }

    /** Receives each spring value. */
    private interface ValueSink {
        void accept(float value);
    }

    /**
     * Starts a spring from {@code from} to {@code to}, replacing a running one. The end callback
     * runs when the spring settles, not when it is cancelled.
     */
    @NonNull
    private SpringAnimation glide(@Nullable SpringAnimation running, float from, float to,
            ValueSink sink, Runnable onEnd, int springAttr, float minChange) {
        stopSpring(running);
        SpringForce force = Motion.spring(getContext(), springAttr);
        force.setFinalPosition(to);
        SpringAnimation spring = new SpringAnimation(new FloatValueHolder(from));
        spring.setSpring(force);
        spring.setStartValue(from);
        spring.setMinimumVisibleChange(minChange);
        spring.addUpdateListener((animation, value, velocity) -> sink.accept(value));
        spring.addEndListener((animation, canceled, value, velocity) -> {
            if (!canceled) {
                onEnd.run();
            }
        });
        spring.start();
        return spring;
    }

    private static void stopSpring(@Nullable SpringAnimation spring) {
        if (spring != null && spring.isRunning()) {
            spring.cancel();
        }
    }

    private void stopHideSpring() {
        stopSpring(hideSpring);
        hideSpring = null;
    }

    private static float clamp01(float value) {
        return Math.max(NO_PROGRESS, Math.min(FULL_PROGRESS, value));
    }

    private static ShapeAppearanceModel resolveIndicatorShape(NavigationBarView bar) {
        ShapeAppearanceModel shape = bar.getItemActiveIndicatorShapeAppearance();
        if (shape != null) {
            return shape;
        }
        return ShapeAppearanceModel.builder()
                .setAllCornerSizes(new RelativeCornerSize(0.5f)).build();
    }

    // Sliding indicator -------------------------------------------------------------------

    /** Finds the selected item's view, or null before the items exist. */
    @Nullable
    private View selectedItemView() {
        if (!(items.getChildAt(0) instanceof ViewGroup)) {
            return null;
        }
        ViewGroup menuView = (ViewGroup) items.getChildAt(0);
        for (int i = 0; i < menuView.getChildCount(); i++) {
            View child = menuView.getChildAt(i);
            if (child.isSelected() && child.getVisibility() == VISIBLE) {
                return child;
            }
        }
        return null;
    }

    /**
     * The cheap per-frame question: is the item the indicator sits on still the selected one? A
     * move of the items always comes with a layout pass, which syncs the indicator itself, so a
     * frame only needs to look for a new selection (or for the first placement).
     */
    private boolean selectionMayHaveChanged() {
        View item = indicatorItem;
        return item == null || !item.isSelected() || item.getVisibility() != VISIBLE;
    }

    /**
     * Keeps the indicator over the selected item. The indicator is laid out at the selected
     * item's spot; a new selection starts a spring that moves its translation from the old spot
     * to zero, so the rest state is exactly where the Material indicator would be. Does nothing
     * (no layout, no visibility change) when the spot is the one it already has.
     */
    private void syncIndicator() {
        View item = selectedItemView();
        View source = item == null ? null : item.findViewById(
                com.google.android.material.R.id.navigation_bar_item_active_indicator_view);
        if (source == null || source.getWidth() == 0 || source.getHeight() == 0) {
            if (indicatorPlaced || indicator.getVisibility() != INVISIBLE) {
                indicator.setVisibility(INVISIBLE);
            }
            indicatorPlaced = false;
            indicatorItem = null;
            return;
        }
        Rect target = indicatorTarget;
        target.set(0, 0, source.getWidth(), source.getHeight());
        offsetDescendantRectToMyCoords(source, target);

        boolean moved = indicatorItem != item;
        boolean springing = indicatorSpring != null && indicatorSpring.isRunning();
        if (indicatorPlaced && !moved && target.equals(placedTarget)) {
            if (!springing) {
                resetIndicatorOffset();
            }
            return;
        }

        float visualLeft = indicatorLeft + indicator.getTranslationX();
        indicatorItem = item;
        indicator.layout(target.left, target.top, target.right, target.bottom);
        indicatorLayoutPasses++;
        placedTarget.set(target);
        indicatorLeft = target.left;
        if (indicator.getVisibility() != VISIBLE) {
            indicator.setVisibility(VISIBLE);
        }

        if (!indicatorPlaced) {
            indicatorPlaced = true;
            resetIndicatorOffset();
        } else if (moved && motionAllowed() && visualLeft != target.left) {
            glideIndicator(visualLeft - target.left);
        } else if (!springing) {
            resetIndicatorOffset();
        }
    }

    private void resetIndicatorOffset() {
        stopSpring(indicatorSpring);
        indicatorSpring = null;
        if (indicator.getTranslationX() != 0f) {
            indicator.setTranslationX(0f);
        }
        if (indicator.getScaleX() != 1f) {
            indicator.setScaleX(1f);
        }
    }

    /** Springs the indicator's offset from {@code offset} pixels to zero, stretching slightly. */
    private void glideIndicator(float offset) {
        stopSpring(indicatorSpring);
        float travel = Math.max(1f, Math.abs(offset));
        indicator.setTranslationX(offset);
        indicatorSpring = glide(null, offset, 0f, value -> {
            indicator.setTranslationX(value);
            indicator.setScaleX(1f + INDICATOR_STRETCH * Math.min(1f, Math.abs(value) / travel));
        }, this::resetIndicatorOffset,
                com.google.android.material.R.attr.motionSpringFastSpatial,
                DynamicAnimation.MIN_VISIBLE_CHANGE_PIXELS);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        syncIndicator();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0) {
            laidOutHeight = h;
        }
        updateShape();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(indicatorSync);
        applyProgress();
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(indicatorSync);
        indicatorItem = null;
        // Springs must not outlive the view: stop them and jump to the end state.
        stopSpring(styleSpring);
        styleSpring = null;
        if (indicatorSpring != null) {
            resetIndicatorOffset();
        }
        if (hideSpring != null) {
            stopHideSpring();
            hideProgress = suppressed ? FULL_PROGRESS : NO_PROGRESS;
            slidingOut = false;
            if (suppressed) {
                super.setVisibility(GONE);
            }
        }
        if (appearance != null) {
            floatProgress = appearance.getStyle() == NavigationStyle.FLOAT
                    ? FULL_PROGRESS : NO_PROGRESS;
        }
        super.onDetachedFromWindow();
    }

    /** Derives margins, padding, shape, color and shadow from the current progress. */
    private void applyProgress() {
        int sideMargin = Math.round(floatMarginPx * floatProgress);
        // Float leaves a small gap above the pill so content never touches it.
        int topMargin = Math.round(floatMarginPx * FLOAT_TOP_GAP_RATIO * floatProgress);
        int bottomMargin = Math.round((floatMarginPx + bottomSystemInset) * floatProgress);
        if (hideProgress > NO_PROGRESS) {
            // Sliding out: a shrinking bottom margin lets the content grow while the bar
            // moves down and off the parent, so the layout follows the spring.
            int height = getHeight() > 0 ? getHeight() : laidOutHeight;
            topMargin = Math.round(topMargin * (FULL_PROGRESS - hideProgress));
            bottomMargin -= Math.round((height + bottomMargin) * hideProgress);
        }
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
        int fill = MaterialColors.layer(compactColor, floatColor, floatProgress);
        if (!fillColorApplied || fill != lastFillColor) {
            background.setFillColor(ColorStateList.valueOf(fill));
            lastFillColor = fill;
            fillColorApplied = true;
        }
        setElevation(floatElevationPx * floatProgress);
        updateShape();
    }

    private void updateShape() {
        float halfHeight = getHeight() / 2f;
        float top = lerp(compactTopCornerPx, halfHeight, floatProgress);
        float bottom = lerp(0f, halfHeight, floatProgress);
        top = Math.min(top, halfHeight);
        bottom = Math.min(bottom, halfHeight);
        if (top == lastShapeTop && bottom == lastShapeBottom) {
            return;
        }
        lastShapeTop = top;
        lastShapeBottom = bottom;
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
