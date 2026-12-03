package com.h2ok.prannsss.app.ui.motion;

import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;

import java.lang.reflect.Method;

/**
 * Test helper: sets the system animator duration scale in both places Android reads it, the
 * Settings value and the static scale inside {@link ValueAnimator} (a hidden API).
 */
public final class AnimatorScale {

    private AnimatorScale() {
    }

    public static void set(Context context, float scale) {
        Settings.Global.putFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, scale);
        setStatic(scale);
    }

    /**
     * Puts the static scale back to the normal value and drops the spring frame handler, for
     * @After. The handler is a thread-local that would otherwise keep a stale "frame already
     * scheduled" flag into the next test.
     */
    public static void reset() {
        setStatic(1f);
        try {
            java.lang.reflect.Field field = Class.forName(
                    "androidx.dynamicanimation.animation.AnimationHandler")
                    .getDeclaredField("sAnimatorHandler");
            field.setAccessible(true);
            ((ThreadLocal<?>) field.get(null)).remove();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void setStatic(float scale) {
        try {
            Method method = ValueAnimator.class.getDeclaredMethod("setDurationScale",
                    float.class);
            method.setAccessible(true);
            method.invoke(null, scale);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
