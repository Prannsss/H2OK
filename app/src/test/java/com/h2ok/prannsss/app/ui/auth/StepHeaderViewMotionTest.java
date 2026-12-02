package com.h2ok.prannsss.app.ui.auth;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.view.ContextThemeWrapper;
import android.widget.FrameLayout;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;
import com.h2ok.prannsss.app.ui.motion.MeterProbe;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StepHeaderViewMotionTest {

    private static final int HALF = 5000;
    private static final int FULL = 10000;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private StepHeaderView attached(float scale) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatorScale.set(activity, scale);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        StepHeaderView header = new StepHeaderView(themed, null);
        FrameLayout root = new FrameLayout(themed);
        root.addView(header, 600, 200);
        activity.setContentView(root);
        Robolectric.flushForegroundThreadScheduler();
        return header;
    }

    private static com.google.android.material.progressindicator.LinearProgressIndicator bar(
            StepHeaderView header) {
        return header.findViewById(R.id.stepProgress);
    }

    @Test
    public void animationsOffShowsTheStepAtOnce() {
        StepHeaderView header = attached(0f);

        header.setStep(1, 2, "About you");
        assertEquals(HALF, MeterProbe.shown(bar(header)));
        header.setStep(2, 2, "Address");
        assertEquals(FULL, MeterProbe.shown(bar(header)));
    }

    @Test
    public void firstStepFillsFromFlatAndTheNextOneGlides() {
        StepHeaderView header = attached(1f);

        header.setStep(1, 2, "About you");
        assertEquals("starts flat", 0, MeterProbe.shown(bar(header)));
        MeterProbe.settle();
        assertEquals(HALF, MeterProbe.shown(bar(header)));

        header.setStep(2, 2, "Address");
        assertEquals("glides from the current fill", HALF, MeterProbe.shown(bar(header)));
        MeterProbe.settle();
        assertEquals(FULL, MeterProbe.shown(bar(header)));
    }
}
