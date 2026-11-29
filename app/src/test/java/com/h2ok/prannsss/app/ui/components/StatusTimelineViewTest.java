package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;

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
}
