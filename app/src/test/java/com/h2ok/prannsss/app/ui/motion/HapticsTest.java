package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class HapticsTest {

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

    private static final class RecordingView extends View {
        private final List<Integer> constants = new ArrayList<>();

        RecordingView(Context context) {
            super(context);
        }

        @Override
        public boolean performHapticFeedback(int feedbackConstant) {
            constants.add(feedbackConstant);
            return true;
        }
    }

    @Test
    public void constantsPerApiLevel() {
        assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, Haptics.confirmConstant(26));
        assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, Haptics.confirmConstant(29));
        assertEquals(HapticFeedbackConstants.CONFIRM, Haptics.confirmConstant(30));
        assertEquals(HapticFeedbackConstants.CONFIRM, Haptics.confirmConstant(36));
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, Haptics.tickConstant(26));
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, Haptics.tickConstant(33));
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, Haptics.tickConstant(34));
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, Haptics.tickConstant(36));
    }

    @Test
    public void onPerformsTheConstantOfThisApiLevel() {
        RecordingView view = new RecordingView(ApplicationProvider.getApplicationContext());
        Haptics haptics = new Haptics(new FakePrefs());
        haptics.confirm(view);
        haptics.tick(view);
        assertEquals(List.of(HapticFeedbackConstants.CONFIRM, HapticFeedbackConstants.SEGMENT_TICK),
                view.constants);
    }

    @Test
    public void offDoesNothingAndOnAgainWorks() {
        RecordingView view = new RecordingView(ApplicationProvider.getApplicationContext());
        FakePrefs prefs = new FakePrefs();
        Haptics haptics = new Haptics(prefs);
        prefs.setEnabled(false);
        haptics.confirm(view);
        haptics.tick(view);
        assertTrue(view.constants.isEmpty());
        prefs.setEnabled(true);
        haptics.tick(view);
        assertEquals(1, view.constants.size());
    }

    @Test
    public void sharedPreferencesPrefsDefaultOnAndPersist() {
        Context context = ApplicationProvider.getApplicationContext();
        SharedPreferencesHapticsPrefs prefs = new SharedPreferencesHapticsPrefs(context);
        assertTrue(prefs.isEnabled());
        assertEquals(Boolean.TRUE, prefs.observe().getValue());
        prefs.setEnabled(false);
        assertFalse(prefs.isEnabled());
        assertEquals(Boolean.FALSE, prefs.observe().getValue());
        assertFalse(new SharedPreferencesHapticsPrefs(context).isEnabled());
    }
}
