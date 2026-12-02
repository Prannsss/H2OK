package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.view.ContextThemeWrapper;
import android.widget.FrameLayout;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class HourlyBarsViewMotionTest {

    private static final float DELTA = 0.0001f;
    private static final int PEAK_HOUR = 9;
    private static final int OTHER_HOUR = 14;

    private Activity activity;
    private FrameLayout root;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private HourlyBarsView attachedChart(float scale) {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatorScale.set(activity, scale);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        HourlyBarsView view = new HourlyBarsView(themed);
        root = new FrameLayout(themed);
        root.addView(view, 600, 400);
        activity.setContentView(root);
        Robolectric.flushForegroundThreadScheduler();
        return view;
    }

    private static List<Long> totals(long peak, long other) {
        List<Long> list = new ArrayList<>();
        for (int i = 0; i < HourlyBarsView.HOURS_PER_DAY; i++) {
            list.add(0L);
        }
        list.set(PEAK_HOUR, peak);
        list.set(OTHER_HOUR, other);
        return list;
    }

    private static void playTo(HourlyBarsView view, float fraction) {
        ValueAnimator animator = view.runningAnimator();
        assertNotNull(animator);
        animator.setCurrentPlayTime((long) (animator.getDuration() * fraction));
    }

    @Test
    public void barsGrowFromTheBaselineTheFirstTimeDataArrives() {
        HourlyBarsView view = attachedChart(1f);

        view.setData(totals(100_000L, 50_000L), 6, 21, 10);

        assertNotNull(view.runningAnimator());
        assertEquals("starts on the baseline", 0f, view.drawnShare(PEAK_HOUR), DELTA);
        playTo(view, 0.5f);
        float middle = view.drawnShare(PEAK_HOUR);
        assertTrue("part way up: " + middle, middle > 0f && middle < 1f);
        playTo(view, 1f);
        view.runningAnimator().end();
        assertEquals(1f, view.drawnShare(PEAK_HOUR), DELTA);
        assertEquals(0.5f, view.drawnShare(OTHER_HOUR), DELTA);
        assertNull(view.runningAnimator());
    }

    @Test
    public void laterDataGlidesFromTheCurrentHeightsAndNeverRegrows() {
        HourlyBarsView view = attachedChart(1f);
        view.setData(totals(100_000L, 50_000L), 6, 21, 10);
        view.runningAnimator().end();

        view.setData(totals(100_000L, 100_000L), 6, 21, 10);

        assertNotNull(view.runningAnimator());
        assertEquals("starts from the old height", 0.5f, view.drawnShare(OTHER_HOUR), DELTA);
        assertEquals("a bar that did not change stays", 1f, view.drawnShare(PEAK_HOUR), DELTA);
        playTo(view, 0.5f);
        float middle = view.drawnShare(OTHER_HOUR);
        assertTrue("between old and new: " + middle, middle > 0.5f && middle < 1f);
        view.runningAnimator().end();
        assertEquals(1f, view.drawnShare(OTHER_HOUR), DELTA);
    }

    @Test
    public void anIdenticalRefreshDoesNotMoveAnything() {
        HourlyBarsView view = attachedChart(1f);
        view.setData(totals(100_000L, 50_000L), 6, 21, 10);
        ValueAnimator first = view.runningAnimator();
        playTo(view, 0.5f);

        view.setData(totals(100_000L, 50_000L), 6, 21, 11);

        assertSame("the running grow is left alone", first, view.runningAnimator());
        first.end();
        view.setData(totals(100_000L, 50_000L), 6, 21, 10);
        assertNull(view.runningAnimator());
        assertEquals(1f, view.drawnShare(PEAK_HOUR), DELTA);
    }

    @Test
    public void animationsOffShowTheBarsAtOnceAndNeverAnimate() {
        HourlyBarsView view = attachedChart(0f);

        view.setData(totals(100_000L, 50_000L), 6, 21, 10);

        assertNull(view.runningAnimator());
        assertEquals(1f, view.drawnShare(PEAK_HOUR), DELTA);
        assertEquals(0.5f, view.drawnShare(OTHER_HOUR), DELTA);
        view.setData(totals(100_000L, 100_000L), 6, 21, 10);
        assertNull(view.runningAnimator());
        assertEquals(1f, view.drawnShare(OTHER_HOUR), DELTA);
    }

    @Test
    public void detachingEndsTheAnimationAtTheEndState() {
        HourlyBarsView view = attachedChart(1f);
        view.setData(totals(100_000L, 50_000L), 6, 21, 10);
        playTo(view, 0.3f);

        root.removeView(view);

        assertNull(view.runningAnimator());
        assertEquals(1f, view.drawnShare(PEAK_HOUR), DELTA);
    }

    @Test
    public void dataThatArrivesBeforeTheChartIsOnScreenGrowsWhenItAttaches() {
        HourlyBarsView view = attachedChart(1f);
        root.removeView(view);

        view.setData(totals(100_000L, 50_000L), 6, 21, 10);
        assertNull(view.runningAnimator());
        assertEquals(0f, view.drawnShare(PEAK_HOUR), DELTA);

        root.addView(view, 600, 400);

        assertNotNull(view.runningAnimator());
        assertEquals(0f, view.drawnShare(PEAK_HOUR), DELTA);
        view.runningAnimator().end();
        assertEquals(1f, view.drawnShare(PEAK_HOUR), DELTA);
    }
}
