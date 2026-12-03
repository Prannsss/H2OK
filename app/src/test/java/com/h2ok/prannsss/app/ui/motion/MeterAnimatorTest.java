package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.h2ok.prannsss.app.R;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MeterAnimatorTest {

    private static final long FRAME_MS = 16L;
    private static final long SETTLE_MS = 3000L;

    private static LinearProgressIndicator inflateBar(ContextThemeWrapper themed) {
        FrameLayout holder = new FrameLayout(themed);
        LayoutInflater.from(themed).inflate(R.layout.view_utang_meter, holder, true);
        return holder.findViewById(R.id.utangMeterBar);
    }

    @After
    public void restoreAnimatorScale() {
        AnimatorScale.reset();
    }

    private LinearProgressIndicator attachedBar() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        // MDC reads the animator scale when the bar becomes visible, so set it before attaching.
        AnimatorScale.set(activity, 1f);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        LinearProgressIndicator bar = inflateBar(themed);
        FrameLayout root = new FrameLayout(themed);
        ((ViewGroup) bar.getParent()).removeView(bar);
        root.addView(bar, 600, 40);
        activity.setContentView(root);
        Robolectric.flushForegroundThreadScheduler();
        return bar;
    }

    private static void setAnimatorScale(LinearProgressIndicator bar, float scale) {
        AnimatorScale.set(bar.getContext(), scale);
    }

    /** The fill that is drawn right now, 0..10000 (the spring's position, not the target). */
    private static int shown(LinearProgressIndicator bar) {
        try {
            java.lang.reflect.Method m = bar.getProgressDrawable().getClass()
                    .getDeclaredMethod("getIndicatorFraction");
            m.setAccessible(true);
            return Math.round((float) m.invoke(bar.getProgressDrawable()) * 10000f);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Runs the frames until every spring has come to rest. */
    private static void settle() {
        advance(FRAME_MS);
        advance(FRAME_MS);
        advance(SETTLE_MS);
    }

    private static void advance(long ms) {
        for (long t = 0; t < ms; t += FRAME_MS) {
            ShadowLooper.idleMainLooper(FRAME_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    @Test
    public void animationsOffJumpsToValue() {
        LinearProgressIndicator bar = attachedBar();
        setAnimatorScale(bar, 0f);
        MeterAnimator.animateTo(bar, 70);
        assertEquals(70, bar.getProgress());
        assertEquals(0, bar.getWaveSpeed());
        assertEquals(7000, shown(bar));
    }

    @Test
    public void firstCallStartsFromZeroAndEndsAtValue() {
        LinearProgressIndicator bar = attachedBar();
        MeterAnimator.animateTo(bar, 60);
        assertEquals(60, bar.getProgress());
        assertEquals("starts flat", 0, shown(bar));
        settle();
        assertEquals(6000, shown(bar));
    }

    @Test
    public void secondCallGlidesFromCurrentValue() {
        LinearProgressIndicator bar = attachedBar();
        MeterAnimator.animateTo(bar, 40);
        settle();
        assertEquals(4000, shown(bar));
        MeterAnimator.animateTo(bar, 90);
        assertEquals("does not restart from zero", 4000, shown(bar));
        settle();
        assertEquals(9000, shown(bar));
    }

    @Test
    public void clampsAndSetInstantAndFromZero() {
        LinearProgressIndicator bar = attachedBar();
        MeterAnimator.setInstant(bar, 150);
        assertEquals(100, bar.getProgress());
        assertEquals(10000, shown(bar));
        MeterAnimator.animateFromZero(bar, 50);
        assertEquals(0, shown(bar));
        settle();
        assertEquals(5000, shown(bar));
    }

    @Test
    public void notYetAttachedStartsWhenAttached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        // MDC reads the animator scale when the bar becomes visible, so set it before attaching.
        AnimatorScale.set(activity, 1f);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        LinearProgressIndicator bar = inflateBar(themed);
        setAnimatorScale(bar, 1f);
        MeterAnimator.animateTo(bar, 80);
        assertEquals(0, shown(bar));
        FrameLayout root = new FrameLayout(themed);
        ((ViewGroup) bar.getParent()).removeView(bar);
        root.addView(bar, 600, 40);
        activity.setContentView(root);
        Robolectric.flushForegroundThreadScheduler();
        settle();
        assertEquals(8000, shown(bar));
    }

    @Test
    public void detachJumpsToEndValue() {
        LinearProgressIndicator bar = attachedBar();
        setAnimatorScale(bar, 1f);
        MeterAnimator.animateTo(bar, 80);
        advance(30);
        ((FrameLayout) bar.getParent()).removeView(bar);
        assertEquals(8000, shown(bar));
    }
}
