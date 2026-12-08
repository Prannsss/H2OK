package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationAppearance;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationStyle;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

/** End positions and motion of the navigation bar's indicator, style switch and hide/show. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class PillNavigationBarMotionTest {

    private static final long FRAME_MS = 16L;
    private static final long SETTLE_MS = 3000L;
    private static final float TOLERANCE_PX = 1.5f;

    private Activity activity;
    private PillNavigationBar bar;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private void start(float animatorScale) {
        // Drop spring frame state a previous test on this thread may have left behind.
        AnimatorScale.reset();
        org.robolectric.android.controller.ActivityController<Activity> controller =
                Robolectric.buildActivity(Activity.class);
        controller.get().setTheme(R.style.Theme_H2OK);
        activity = controller.setup().get();
        AnimatorScale.set(activity, animatorScale);
        LinearLayout root = new LinearLayout(new android.view.ContextThemeWrapper(activity,
                R.style.Theme_H2OK));
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(new View(root.getContext()), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bar = new PillNavigationBar(root.getContext());
        bar.setMenu(R.menu.menu_owner_bottom_nav);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        activity.setContentView(root);
        bar.setAppearance(NavigationAppearance.DEFAULT, false);
        advance(FRAME_MS * 3);
    }

    private static void advance(long ms) {
        for (long t = 0; t < ms; t += FRAME_MS) {
            ShadowLooper.idleMainLooper(FRAME_MS, TimeUnit.MILLISECONDS);
        }
    }

    /** Left edge of the Material indicator of the selected item, in the bar's coordinates. */
    private float selectedItemLeft() {
        ViewGroup menuView = (ViewGroup) bar.getNavigationView().getChildAt(0);
        for (int i = 0; i < menuView.getChildCount(); i++) {
            View item = menuView.getChildAt(i);
            if (item.isSelected()) {
                View source = item.findViewById(
                        com.google.android.material.R.id.navigation_bar_item_active_indicator_view);
                Rect rect = new Rect(0, 0, source.getWidth(), source.getHeight());
                bar.offsetDescendantRectToMyCoords(source, rect);
                return rect.left;
            }
        }
        throw new AssertionError("no selected item");
    }

    @Test
    public void indicatorRestsOnTheSelectedItem() {
        start(1f);
        assertEquals(View.VISIBLE, bar.getActiveIndicatorView().getVisibility());
        assertTrue(bar.getActiveIndicatorView().getWidth() > 0);
        assertEquals(selectedItemLeft(), bar.getIndicatorVisualLeft(), TOLERANCE_PX);
    }

    /** Samples a value at every frame drawn, so mid-spring positions can be checked. */
    private java.util.List<Float> sample(java.util.function.Supplier<Float> value) {
        java.util.List<Float> values = new java.util.ArrayList<>();
        bar.getViewTreeObserver().addOnPreDrawListener(() -> {
            values.add(value.get());
            return true;
        });
        return values;
    }

    @Test
    public void indicatorGlidesToANewSelectionWithOnlyASmallOvershoot() {
        start(1f);
        float from = bar.getIndicatorVisualLeft();
        java.util.List<Float> xs = sample(bar::getIndicatorVisualLeft);
        bar.getNavigationView().setSelectedItemId(R.id.navOwnerOrders);
        advance(SETTLE_MS);
        float target = selectedItemLeft();
        assertTrue(target > from);
        float travel = target - from;
        float max = Float.NEGATIVE_INFINITY;
        boolean wasBetween = false;
        for (float x : xs) {
            max = Math.max(max, x);
            wasBetween |= x > from + TOLERANCE_PX && x < target - TOLERANCE_PX;
        }
        assertTrue("moved through the middle, not a jump", wasBetween);
        assertTrue("overshoot stays small: " + (max - target), max - target < travel * 0.15f);
        assertEquals(target, bar.getIndicatorVisualLeft(), TOLERANCE_PX);
        assertEquals(1f, bar.getActiveIndicatorView().getScaleX(), 0.001f);
    }

    @Test
    public void indicatorJumpsWhenAnimationsAreOff() {
        start(0f);
        bar.getNavigationView().setSelectedItemId(R.id.navOwnerCustomers);
        advance(FRAME_MS * 2);
        assertEquals(selectedItemLeft(), bar.getIndicatorVisualLeft(), TOLERANCE_PX);
        assertEquals(1f, bar.getActiveIndicatorView().getScaleX(), 0.001f);
    }

    @Test
    public void styleSwitchSpringsToFloatAndBack() {
        start(1f);
        bar.setAppearance(new NavigationAppearance(NavigationStyle.COMPACT, true), false);
        advance(FRAME_MS);
        float full = bar.getResources().getDimension(R.dimen.nav_float_margin);
        java.util.List<Float> margins = sample(
                () -> (float) ((ViewGroup.MarginLayoutParams) bar.getLayoutParams()).leftMargin);
        bar.setAppearance(new NavigationAppearance(NavigationStyle.FLOAT, true));
        advance(SETTLE_MS);
        boolean between = false;
        for (float m : margins) {
            between |= m > 0f && m < full;
        }
        assertTrue("in between", between);
        assertEquals(Math.round(full), ((ViewGroup.MarginLayoutParams) bar.getLayoutParams())
                .leftMargin);
        bar.setAppearance(new NavigationAppearance(NavigationStyle.COMPACT, true));
        advance(SETTLE_MS);
        assertEquals(0, ((ViewGroup.MarginLayoutParams) bar.getLayoutParams()).leftMargin);
    }

    @Test
    public void styleSwitchIsInstantWhenAnimationsAreOff() {
        start(0f);
        bar.setAppearance(new NavigationAppearance(NavigationStyle.FLOAT, true));
        assertEquals(Math.round(bar.getResources().getDimension(R.dimen.nav_float_margin)),
                ((ViewGroup.MarginLayoutParams) bar.getLayoutParams()).leftMargin);
    }

    @Test
    public void hidingSlidesOutThenGoneAndShowingSlidesBack() {
        start(1f);
        int bottomBefore = ((ViewGroup.MarginLayoutParams) bar.getLayoutParams()).bottomMargin;
        java.util.List<Float> progress = sample(bar::getHideProgress);
        bar.setSuppressed(true);
        advance(SETTLE_MS);
        boolean between = false;
        for (float p : progress) {
            between |= p > 0f && p < 1f;
        }
        assertTrue("slid through the middle", between);
        assertEquals(View.GONE, bar.getVisibility());
        assertEquals(1f, bar.getHideProgress(), 0f);

        bar.setSuppressed(false);
        assertEquals(View.VISIBLE, bar.getVisibility());
        advance(SETTLE_MS);
        assertEquals(0f, bar.getHideProgress(), 0f);
        assertEquals(bottomBefore,
                ((ViewGroup.MarginLayoutParams) bar.getLayoutParams()).bottomMargin);
    }

    @Test
    public void hidingIsInstantWhenAnimationsAreOff() {
        start(0f);
        bar.setSuppressed(true);
        assertEquals(View.GONE, bar.getVisibility());
        bar.setSuppressed(false);
        assertEquals(View.VISIBLE, bar.getVisibility());
        assertEquals(0f, bar.getHideProgress(), 0f);
    }

    @Test
    public void detachingMidMotionLeavesTheEndState() {
        start(1f);
        bar.getNavigationView().setSelectedItemId(R.id.navOwnerOrders);
        advance(FRAME_MS * 2);
        bar.setSuppressed(true);
        advance(FRAME_MS * 2);
        ((ViewGroup) bar.getParent()).removeView(bar);
        assertEquals(View.GONE, bar.getVisibility());
        assertEquals(1f, bar.getHideProgress(), 0f);
        assertEquals(0f, bar.getActiveIndicatorView().getTranslationX(), 0f);
        advance(SETTLE_MS);
    }

    @Test
    public void anIdleFrameDoesNoLayoutWork() {
        start(1f);
        advance(SETTLE_MS);
        int passes = bar.getIndicatorLayoutPasses();
        int visibility = bar.getActiveIndicatorView().getVisibility();
        float left = bar.getIndicatorVisualLeft();

        for (int i = 0; i < 30; i++) {
            bar.getViewTreeObserver().dispatchOnPreDraw();
            advance(FRAME_MS);
        }

        assertEquals("frames with nothing changed must not lay the indicator out again", passes,
                bar.getIndicatorLayoutPasses());
        assertEquals(visibility, bar.getActiveIndicatorView().getVisibility());
        assertEquals(left, bar.getIndicatorVisualLeft(), 0f);
        assertTrue("no layout may be requested by an idle frame", !bar.isLayoutRequested());
    }

    @Test
    public void aNewSelectionStillMovesTheIndicatorAfterIdleFrames() {
        start(0f);
        advance(FRAME_MS * 10);
        int passes = bar.getIndicatorLayoutPasses();
        bar.getNavigationView().setSelectedItemId(R.id.navOwnerCustomers);
        advance(FRAME_MS * 4);
        assertTrue("selection change is noticed on the next frame",
                bar.getIndicatorLayoutPasses() > passes);
        assertEquals(selectedItemLeft(), bar.getIndicatorVisualLeft(), TOLERANCE_PX);
    }

    @Test
    public void restingStyleChangesDoNotRequestLayoutEveryFrame() {
        start(1f);
        advance(SETTLE_MS);
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) bar.getLayoutParams();
        int bottom = params.bottomMargin;
        bar.setBottomSystemInset(0);
        bar.setBottomSystemInset(0);
        assertEquals(bottom, params.bottomMargin);
        assertTrue(!bar.isLayoutRequested());
    }
}
