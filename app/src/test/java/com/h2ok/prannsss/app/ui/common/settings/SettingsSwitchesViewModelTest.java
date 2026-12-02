package com.h2ok.prannsss.app.ui.common.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.ui.motion.HapticsPrefs;

import org.junit.Rule;
import org.junit.Test;

/** The view models behind the Vibration row and the Notifications screen. */
public class SettingsSwitchesViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static final class MemoryHaptics implements HapticsPrefs {
        private final MutableLiveData<Boolean> enabled = new MutableLiveData<>(true);
        int writes;

        @Override
        public boolean isEnabled() {
            return Boolean.TRUE.equals(enabled.getValue());
        }

        @Override
        public void setEnabled(boolean value) {
            writes++;
            enabled.setValue(value);
        }

        @NonNull
        @Override
        public LiveData<Boolean> observe() {
            return enabled;
        }
    }

    @Test
    public void vibrationStartsOnAndFollowsTheSwitch() {
        MemoryHaptics haptics = new MemoryHaptics();
        VibrationViewModel viewModel = new VibrationViewModel(haptics);
        assertTrue(viewModel.isEnabled().getValue());

        viewModel.setEnabled(false);

        assertFalse(viewModel.isEnabled().getValue());
        assertFalse(haptics.isEnabled());
        viewModel.setEnabled(true);
        assertTrue(haptics.isEnabled());
    }

    @Test
    public void vibrationDoesNotWriteWhenUnchanged() {
        MemoryHaptics haptics = new MemoryHaptics();
        VibrationViewModel viewModel = new VibrationViewModel(haptics);

        viewModel.setEnabled(true);

        assertEquals(0, haptics.writes);
    }

    @Test
    public void notificationsStartAllOn() {
        NotificationSettingsViewModel viewModel = new NotificationSettingsViewModel(new FakeNotificationPrefs());

        assertTrue(viewModel.getSettings().getValue().isMasterEnabled());
        for (NotificationType type : NotificationType.values()) {
            assertTrue(type.name(), viewModel.getSettings().getValue().isAllowed(type));
        }
    }

    @Test
    public void aKindSwitchChangesOnlyThatKind() {
        FakeNotificationPrefs prefs = new FakeNotificationPrefs();
        NotificationSettingsViewModel viewModel = new NotificationSettingsViewModel(prefs);

        viewModel.setTypeEnabled(NotificationType.LOW_STOCK, false);

        assertFalse(prefs.isAllowed(NotificationType.LOW_STOCK));
        assertTrue(prefs.isAllowed(NotificationType.MAINTENANCE));
        assertFalse(viewModel.getSettings().getValue().isTypeEnabled(NotificationType.LOW_STOCK));
    }

    @Test
    public void theMasterSwitchBlocksEveryKindAndRemembersTheirState() {
        FakeNotificationPrefs prefs = new FakeNotificationPrefs();
        NotificationSettingsViewModel viewModel = new NotificationSettingsViewModel(prefs);
        viewModel.setTypeEnabled(NotificationType.NEW_ORDERS, false);

        viewModel.setMasterEnabled(false);

        for (NotificationType type : NotificationType.values()) {
            assertFalse(type.name(), prefs.isAllowed(type));
        }
        viewModel.setMasterEnabled(true);
        assertFalse(prefs.isAllowed(NotificationType.NEW_ORDERS));
        assertTrue(prefs.isAllowed(NotificationType.LOW_STOCK));
    }
}
