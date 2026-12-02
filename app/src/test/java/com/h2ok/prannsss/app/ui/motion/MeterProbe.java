package com.h2ok.prannsss.app.ui.motion;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

/** Test helper: reads what a wavy bar draws right now and runs its spring frames. */
public final class MeterProbe {

    private static final long FRAME_MS = 16L;
    private static final long SETTLE_MS = 3000L;
    private static final float SCALE = 10000f;

    private MeterProbe() {
    }

    /**
     * Returns the fill that is drawn now.
     *
     * @param bar the bar
     * @return 0 to 10000, the spring's position and not the target
     */
    public static int shown(LinearProgressIndicator bar) {
        try {
            java.lang.reflect.Method m = bar.getProgressDrawable().getClass()
                    .getDeclaredMethod("getIndicatorFraction");
            m.setAccessible(true);
            return Math.round((float) m.invoke(bar.getProgressDrawable()) * SCALE);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Runs the frames until every spring has come to rest. */
    public static void settle() {
        advance(FRAME_MS);
        advance(FRAME_MS);
        advance(SETTLE_MS);
    }

    /**
     * Runs frames for a while.
     *
     * @param ms how long, in milliseconds
     */
    public static void advance(long ms) {
        for (long t = 0; t < ms; t += FRAME_MS) {
            ShadowLooper.idleMainLooper(FRAME_MS, TimeUnit.MILLISECONDS);
        }
    }
}
