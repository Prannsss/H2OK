package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.HapticFeedbackConstants;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.button.MaterialButton;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.components.SegmentedGroupView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** Segmented groups tick when the person picks a segment, never for code, never when off. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SegmentedHapticsTest {

    private static final class FakePrefs implements HapticsPrefs {
        private final MutableLiveData<Boolean> live = new MutableLiveData<>(true);

        @Override
        public boolean isEnabled() {
            return Boolean.TRUE.equals(live.getValue());
        }

        @Override
        public void setEnabled(boolean enabled) {
            live.setValue(enabled);
        }

        @Override
        public LiveData<Boolean> observe() {
            return live;
        }
    }

    private static final class RecordingButton extends MaterialButton {
        private final List<Integer> constants;

        RecordingButton(Context context, List<Integer> constants) {
            super(context);
            this.constants = constants;
        }

        @Override
        public boolean performHapticFeedback(int feedbackConstant) {
            constants.add(feedbackConstant);
            return true;
        }
    }

    private final List<Integer> constants = new ArrayList<>();
    private final FakePrefs prefs = new FakePrefs();
    private RecordingButton first;
    private RecordingButton second;
    private SegmentedGroupView group;

    private void build() {
        Context context = new ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.Theme_H2OK);
        group = new SegmentedGroupView(context);
        group.setSingleSelection(true);
        group.setHaptics(new Haptics(prefs));
        first = new RecordingButton(context, constants);
        first.setId(android.view.View.generateViewId());
        first.setCheckable(true);
        second = new RecordingButton(context, constants);
        second.setId(android.view.View.generateViewId());
        second.setCheckable(true);
        group.addView(first);
        group.addView(second);
        group.check(first.getId());
        constants.clear();
    }

    @Test
    public void tapOnAnotherSegmentTicksOnce() {
        build();
        second.setPressed(true);
        second.performClick();
        assertEquals(List.of(HapticFeedbackConstants.SEGMENT_TICK), constants);
        assertEquals(second.getId(), group.getCheckedButtonId());
    }

    @Test
    public void changeFromCodeStaysSilent() {
        build();
        group.check(second.getId());
        assertTrue(constants.isEmpty());
        assertEquals(second.getId(), group.getCheckedButtonId());
    }

    @Test
    public void vibrationOffNeverTicks() {
        build();
        prefs.setEnabled(false);
        second.setPressed(true);
        second.performClick();
        assertTrue(constants.isEmpty());
        assertEquals("the choice still changes", second.getId(), group.getCheckedButtonId());
    }
}
