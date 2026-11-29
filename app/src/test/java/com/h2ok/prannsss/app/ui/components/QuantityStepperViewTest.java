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

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class QuantityStepperViewTest {
    private Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                R.style.Theme_H2OK);
    }

    @Test
    public void clampsToMinAndMax() {
        QuantityStepperView v = new QuantityStepperView(context());
        v.setMaxValue(5);
        v.setValue(-3);
        assertEquals(0, v.getValue());
        v.setValue(50);
        assertEquals(5, v.getValue());
    }

    @Test
    public void tapsFireListenerAndStopAtLimits() {
        QuantityStepperView v = new QuantityStepperView(context());
        v.setMaxValue(2);
        List<Integer> seen = new ArrayList<>();
        v.setOnValueChangeListener((view, value) -> seen.add(value));

        android.view.View plus = v.findViewById(R.id.stepperPlus);
        android.view.View minus = v.findViewById(R.id.stepperMinus);
        assertFalse(minus.isEnabled());
        plus.performClick();
        plus.performClick();
        assertFalse(plus.isEnabled());
        plus.performClick();
        minus.performClick();
        assertEquals(List.of(1, 2, 1), seen);
        assertTrue(plus.isEnabled());
    }

    @Test
    public void buttonsAreAccessible() {
        QuantityStepperView v = new QuantityStepperView(context());
        assertEquals("Decrease", v.findViewById(R.id.stepperMinus).getContentDescription());
        assertEquals("Increase", v.findViewById(R.id.stepperPlus).getContentDescription());
    }

    @Test
    public void stateSurvivesRecreation() {
        QuantityStepperView a = new QuantityStepperView(context());
        // Android only saves state for views with an id, as in a real layout.
        a.setId(android.view.View.generateViewId());
        a.setValue(7);
        android.util.SparseArray<android.os.Parcelable> state = new android.util.SparseArray<>();
        a.saveHierarchyState(state);
        QuantityStepperView b = new QuantityStepperView(context());
        b.setId(a.getId());
        b.restoreHierarchyState(state);
        assertEquals(7, b.getValue());
    }
}
