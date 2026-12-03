package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.components.StatusChip;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

/** A status chip cross-fades only when its tone changes while it is on screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StatusChipFadeTest {

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private static int background(StatusChip chip) {
        return chip.getChipBackgroundColor().getDefaultColor();
    }

    private static void frames(int count) {
        for (int i = 0; i < count; i++) {
            ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS);
        }
    }

    private Activity activity() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AnimatorScale.set(activity, 1f);
        return activity;
    }

    private static StatusChip attached(Activity activity) {
        StatusChip chip = new StatusChip(activity);
        chip.setText("OK");
        FrameLayout root = new FrameLayout(activity);
        root.addView(chip, new FrameLayout.LayoutParams(300, 100));
        activity.setContentView(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 400, 400);
        return chip;
    }

    @Test
    public void firstBindOnADetachedChipChangesAtOnce() {
        Activity activity = activity();
        StatusChip chip = new StatusChip(activity);
        chip.setTone(StatusChip.Tone.SUCCESS);
        int success = background(chip);
        chip.setTone(StatusChip.Tone.ERROR);
        assertFalse(chip.isFading());
        assertNotEquals(success, background(chip));
    }

    @Test
    public void changingToneOnScreenFadesThenEndsOnTheNewColors() {
        Activity activity = activity();
        StatusChip chip = attached(activity);
        chip.setTone(StatusChip.Tone.SUCCESS);
        frames(40);
        int success = background(chip);
        int successText = chip.getCurrentTextColor();
        chip.setTone(StatusChip.Tone.ERROR);
        assertTrue(chip.isFading());
        assertEquals("starts from the old color", success, background(chip));
        frames(4);
        int mid = background(chip);
        assertNotEquals(success, mid);
        frames(40);
        assertFalse(chip.isFading());
        StatusChip reference = new StatusChip(activity);
        reference.setTone(StatusChip.Tone.ERROR);
        assertEquals(background(reference), background(chip));
        assertEquals(reference.getCurrentTextColor(), chip.getCurrentTextColor());
        assertNotEquals(successText, chip.getCurrentTextColor());
    }

    @Test
    public void sameToneDoesNotFade() {
        Activity activity = activity();
        StatusChip chip = attached(activity);
        chip.setTone(StatusChip.Tone.WARNING);
        frames(40);
        chip.setTone(StatusChip.Tone.WARNING);
        assertFalse(chip.isFading());
    }

    @Test
    public void animationsOffChangesAtOnce() {
        Activity activity = activity();
        StatusChip chip = attached(activity);
        chip.setTone(StatusChip.Tone.SUCCESS);
        frames(40);
        AnimatorScale.set(activity, 0f);
        chip.setTone(StatusChip.Tone.ERROR);
        assertFalse(chip.isFading());
        StatusChip reference = new StatusChip(activity);
        reference.setTone(StatusChip.Tone.ERROR);
        assertEquals(background(reference), background(chip));
    }

    @Test
    public void detachingMidFadeJumpsToTheNewColors() {
        Activity activity = activity();
        StatusChip chip = attached(activity);
        chip.setTone(StatusChip.Tone.SUCCESS);
        chip.setTone(StatusChip.Tone.ERROR);
        frames(2);
        ((FrameLayout) chip.getParent()).removeView(chip);
        assertFalse(chip.isFading());
        StatusChip reference = new StatusChip(activity);
        reference.setTone(StatusChip.Tone.ERROR);
        assertEquals(background(reference), background(chip));
    }
}
