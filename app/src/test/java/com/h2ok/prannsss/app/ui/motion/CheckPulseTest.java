package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import com.h2ok.prannsss.app.R;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CheckPulseTest {

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private static View view(float animatorScale) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AnimatorScale.set(activity, animatorScale);
        View view = new View(activity);
        activity.setContentView(view);
        return view;
    }

    @Test
    public void scalesInAndEndsAtRest() {
        View view = view(1f);
        CheckPulse.play(view);
        assertTrue(view.getScaleX() < 1f);
        for (int i = 0; i < 40; i++) {
            ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS);
        }
        assertEquals(1f, view.getScaleX(), 0.001f);
        assertEquals(1f, view.getScaleY(), 0.001f);
    }

    @Test
    public void cancelPutsTheViewAtRest() {
        View view = view(1f);
        CheckPulse.play(view);
        CheckPulse.cancel(view);
        assertEquals(1f, view.getScaleX(), 0.001f);
    }

    @Test
    public void animationsOffStaysAtRest() {
        View view = view(0f);
        CheckPulse.play(view);
        assertEquals(1f, view.getScaleX(), 0.001f);
    }
}
