package com.h2ok.prannsss.app.ui.common.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationPrefsMirror;
import com.h2ok.prannsss.app.databinding.FragmentNotificationSettingsBinding;
import com.h2ok.prannsss.app.live.FakeStationLivePrefs;
import com.h2ok.prannsss.app.live.StationLiveSwitch;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationPrefsMirrorSync;
import com.h2ok.prannsss.app.notifications.NotificationType;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * The Email section (buyer) and the "Keep station live while open" switch (owner) of the Notifications
 * screen, and that every switch change reaches the profile mirror.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class NotificationEmailAndLiveSwitchesTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeNotificationPrefs prefs = new FakeNotificationPrefs();
    private final AtomicInteger mirrorRefreshes = new AtomicInteger();
    private final FakeStationLivePrefs livePrefs = new FakeStationLivePrefs();
    private final AtomicInteger liveOffCalls = new AtomicInteger();

    private final StationLiveSwitch liveSwitch = new StationLiveSwitch() {
        @NonNull
        @Override
        public androidx.lifecycle.LiveData<Boolean> observeEnabled() {
            return livePrefs.observeEnabled();
        }

        @Override
        public void setEnabled(boolean enabled) {
            livePrefs.setEnabled(enabled);
            if (!enabled) {
                liveOffCalls.incrementAndGet();
            }
        }
    };

    private static final class StartedOwner implements LifecycleOwner {
        private final LifecycleRegistry registry = new LifecycleRegistry(this);

        StartedOwner() {
            registry.setCurrentState(Lifecycle.State.RESUMED);
        }

        @NonNull
        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }
    }

    private NotificationSettingsViewModel viewModel() {
        return new NotificationSettingsViewModel(prefs, mirrorRefreshes::incrementAndGet, liveSwitch);
    }

    private FragmentNotificationSettingsBinding bind(NotificationType.Audience audience) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentNotificationSettingsBinding binding = FragmentNotificationSettingsBinding.inflate(
                LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        NotificationSettingsScreen.bind(binding, viewModel(), new StartedOwner(), audience, () -> { });
        return binding;
    }

    @Test
    public void theBuyerSeesTheEmailSectionAndNoLiveSwitch() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.BUYER);

        assertEquals(View.VISIBLE, binding.notificationEmailGroup.getVisibility());
        assertEquals(View.GONE, binding.notificationLiveGroup.getVisibility());
    }

    @Test
    public void theOwnerSeesTheLiveSwitchAndNoEmailSection() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        assertEquals(View.GONE, binding.notificationEmailGroup.getVisibility());
        assertEquals(View.VISIBLE, binding.notificationLiveGroup.getVisibility());
    }

    @Test
    public void bothEmailSwitchesAndTheLiveSwitchStartOn() {
        FragmentNotificationSettingsBinding buyer = bind(NotificationType.Audience.BUYER);
        assertTrue(buyer.notificationEmailOnTheWayRow.isSwitchChecked());
        assertTrue(buyer.notificationEmailDeliveredRow.isSwitchChecked());

        FragmentNotificationSettingsBinding owner = bind(NotificationType.Audience.OWNER);
        assertTrue(owner.notificationLiveRow.isSwitchChecked());
    }

    @Test
    public void flippingAnEmailSwitchSavesItAndRefreshesTheMirror() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.BUYER);

        binding.notificationEmailDeliveredRow.performClick();

        assertFalse(prefs.getSettings().isEmailEnabled(EmailType.DELIVERED));
        assertTrue(prefs.getSettings().isEmailEnabled(EmailType.ON_THE_WAY));
        assertFalse(binding.notificationEmailDeliveredRow.isSwitchChecked());
        assertEquals(1, mirrorRefreshes.get());
    }

    @Test
    public void theMasterSwitchOffDoesNotGreyOrChangeTheEmailSwitches() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.BUYER);

        binding.notificationMasterRow.performClick();

        assertFalse(prefs.getSettings().isMasterEnabled());
        assertFalse(binding.notificationOrderUpdatesRow.isEnabled());
        assertTrue(binding.notificationEmailOnTheWayRow.isEnabled());
        assertTrue(binding.notificationEmailDeliveredRow.isEnabled());
        assertTrue(binding.notificationEmailOnTheWayRow.isSwitchChecked());
        // The email switches still work with the master off.
        binding.notificationEmailOnTheWayRow.performClick();
        assertFalse(prefs.getSettings().isEmailEnabled(EmailType.ON_THE_WAY));
    }

    @Test
    public void everyOtherSwitchChangeAlsoRefreshesTheMirror() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        binding.notificationMasterRow.performClick();
        assertEquals(1, mirrorRefreshes.get());
        binding.notificationMasterRow.performClick();
        assertEquals(2, mirrorRefreshes.get());
        binding.notificationLowStockRow.performClick();
        assertEquals(3, mirrorRefreshes.get());
        binding.notificationNewOrdersRow.performClick();
        assertEquals(4, mirrorRefreshes.get());
    }

    @Test
    public void anUnchangedValueDoesNotRefreshTheMirror() {
        NotificationSettingsViewModel viewModel = viewModel();

        viewModel.setMasterEnabled(true);
        viewModel.setTypeEnabled(NotificationType.NEW_ORDERS, true);
        viewModel.setEmailEnabled(EmailType.DELIVERED, true);

        assertEquals(0, mirrorRefreshes.get());
    }

    @Test
    public void theEmailChoiceReachesTheProfileMirror() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn("buyer-1", "b@x.com");
        FakeNotificationPrefsMirror mirror = new FakeNotificationPrefsMirror();
        NotificationPrefsMirrorSync sync = new NotificationPrefsMirrorSync(prefs, auth, mirror);
        NotificationSettingsViewModel viewModel = new NotificationSettingsViewModel(prefs, sync::refresh,
                liveSwitch);

        viewModel.setEmailEnabled(EmailType.ON_THE_WAY, false);

        assertFalse(mirror.get("buyer-1").isEmailEnabled(EmailType.ON_THE_WAY));
        assertTrue(mirror.get("buyer-1").isEmailEnabled(EmailType.DELIVERED));
    }

    @Test
    public void theLiveSwitchOffIsSavedAndStopsTheService() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        binding.notificationLiveRow.performClick();

        assertFalse(livePrefs.isEnabled());
        assertEquals(1, liveOffCalls.get());
        assertFalse(binding.notificationLiveRow.isSwitchChecked());
        // The live switch is not a push preference and does not touch the mirror.
        assertEquals(0, mirrorRefreshes.get());
    }
}
