package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StatusTimelineViewTest {
    private Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                R.style.Theme_H2OK);
    }

    @Test
    public void buildsOneRowPerStepWithDescriptions() {
        StatusTimelineView v = new StatusTimelineView(context());
        v.setSteps(Arrays.asList(
                new StatusTimelineView.Step("Pending", "9:02 AM", StatusTimelineView.State.DONE),
                new StatusTimelineView.Step("Accepted", "9:05 AM", StatusTimelineView.State.CURRENT),
                new StatusTimelineView.Step("Completed", null, StatusTimelineView.State.UPCOMING)));
        assertEquals(3, v.getChildCount());
        assertEquals("Pending, done, 9:02 AM", v.getChildAt(0).getContentDescription().toString());
        assertEquals("Accepted, current, 9:05 AM",
                v.getChildAt(1).getContentDescription().toString());
        assertEquals("Completed, upcoming", v.getChildAt(2).getContentDescription().toString());
        v.setSteps(Arrays.asList(
                new StatusTimelineView.Step("Only", null, StatusTimelineView.State.CURRENT)));
        assertEquals(1, v.getChildCount());
    }

    @Test
    public void stepExposesValuesThroughGetters() {
        StatusTimelineView.Step step =
                new StatusTimelineView.Step("Accepted", null, StatusTimelineView.State.DONE);
        assertEquals("Accepted", step.getLabel());
        assertNull(step.getTime());
        assertEquals(StatusTimelineView.State.DONE, step.getState());
        assertTrue(step.toString().contains("Accepted"));
    }

    @Test
    public void stepEqualityAndHashCodeUseAllFields() {
        StatusTimelineView.Step a =
                new StatusTimelineView.Step("A", "1", StatusTimelineView.State.DONE);
        StatusTimelineView.Step same =
                new StatusTimelineView.Step("A", "1", StatusTimelineView.State.DONE);
        assertEquals(a, same);
        assertEquals(a.hashCode(), same.hashCode());
        assertNotEquals(a, new StatusTimelineView.Step("B", "1", StatusTimelineView.State.DONE));
        assertNotEquals(a, new StatusTimelineView.Step("A", null, StatusTimelineView.State.DONE));
        assertNotEquals(a,
                new StatusTimelineView.Step("A", "1", StatusTimelineView.State.CURRENT));
    }

    @Test
    public void stepRejectsNullRequiredArguments() {
        assertThrows(NullPointerException.class,
                () -> new StatusTimelineView.Step(null, null, StatusTimelineView.State.DONE));
        assertThrows(NullPointerException.class,
                () -> new StatusTimelineView.Step("A", null, null));
    }

    @Test
    public void setStepsCopiesTheInputList() {
        StatusTimelineView v = new StatusTimelineView(context());
        List<StatusTimelineView.Step> input = new ArrayList<>();
        input.add(new StatusTimelineView.Step("A", null, StatusTimelineView.State.DONE));
        v.setSteps(input);
        input.add(new StatusTimelineView.Step("B", null, StatusTimelineView.State.UPCOMING));
        assertEquals(1, v.getStepCount());
        assertEquals(1, v.getSteps().size());
    }

    @Test
    public void getStepsIsUnmodifiable() {
        StatusTimelineView v = new StatusTimelineView(context());
        v.setSteps(Arrays.asList(
                new StatusTimelineView.Step("A", null, StatusTimelineView.State.DONE)));
        List<StatusTimelineView.Step> out = v.getSteps();
        assertThrows(UnsupportedOperationException.class, () -> out.add(out.get(0)));
        assertThrows(NullPointerException.class, () -> v.setSteps(null));
    }
}
