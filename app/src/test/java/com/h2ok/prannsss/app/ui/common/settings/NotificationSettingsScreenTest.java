package com.h2ok.prannsss.app.ui.common.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentNotificationSettingsBinding;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

/** The Notifications screen wiring: rows per role, greyed kind switches under a master off, saving. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class NotificationSettingsScreenTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeNotificationPrefs prefs = new FakeNotificationPrefs();
    private final AtomicInteger systemOpened = new AtomicInteger();

    private static final class StartedOwner implements LifecycleOwner {
        private final LifecycleRegistry registry = new LifecycleRegistry(this);

        StartedOwner() {
            registry.setCurrentState(Lifecycle.State.RESUMED);
        }

        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }
    }

    private FragmentNotificationSettingsBinding bind(NotificationType.Audience audience) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentNotificationSettingsBinding binding = FragmentNotificationSettingsBinding.inflate(
                LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        NotificationSettingsScreen.bind(binding, new NotificationSettingsViewModel(prefs), new StartedOwner(),
                audience, systemOpened::incrementAndGet);
        return binding;
    }

    @Test
    public void theOwnerSeesNewOrdersLowStockAndMaintenanceOnly() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        assertEquals(View.VISIBLE, binding.notificationNewOrdersRow.getVisibility());
        assertEquals(View.VISIBLE, binding.notificationLowStockRow.getVisibility());
        assertEquals(View.VISIBLE, binding.notificationMaintenanceRow.getVisibility());
        assertEquals(View.GONE, binding.notificationOrderUpdatesRow.getVisibility());
        assertEquals(View.GONE, binding.notificationDeliveryRemindersRow.getVisibility());
    }

    @Test
    public void theBuyerSeesOrderUpdatesAndDeliveryRemindersOnly() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.BUYER);

        assertEquals(View.GONE, binding.notificationNewOrdersRow.getVisibility());
        assertEquals(View.GONE, binding.notificationLowStockRow.getVisibility());
        assertEquals(View.GONE, binding.notificationMaintenanceRow.getVisibility());
        assertEquals(View.VISIBLE, binding.notificationOrderUpdatesRow.getVisibility());
        assertEquals(View.VISIBLE, binding.notificationDeliveryRemindersRow.getVisibility());
    }

    @Test
    public void everySwitchStartsOnAndEnabled() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        assertTrue(binding.notificationMasterRow.isSwitchChecked());
        assertTrue(binding.notificationLowStockRow.isSwitchChecked());
        assertTrue(binding.notificationLowStockRow.isEnabled());
    }

    @Test
    public void flippingAKindSwitchSavesIt() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        binding.notificationLowStockRow.performClick();

        assertFalse(prefs.getSettings().isTypeEnabled(NotificationType.LOW_STOCK));
        assertFalse(binding.notificationLowStockRow.isSwitchChecked());
        assertTrue(prefs.getSettings().isTypeEnabled(NotificationType.MAINTENANCE));
    }

    @Test
    public void theMasterOffGreysTheKindSwitchesAndTheyIgnoreTaps() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        binding.notificationMasterRow.performClick();

        assertFalse(prefs.getSettings().isMasterEnabled());
        assertFalse(binding.notificationNewOrdersRow.isEnabled());
        assertFalse(binding.notificationLowStockRow.isEnabled());
        assertFalse(binding.notificationMaintenanceRow.isEnabled());
        assertTrue("their own state is kept", binding.notificationLowStockRow.isSwitchChecked());

        binding.notificationLowStockRow.performClick();
        assertTrue(prefs.getSettings().isTypeEnabled(NotificationType.LOW_STOCK));
    }

    @Test
    public void theMasterBackOnEnablesTheKindSwitchesAgain() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.BUYER);
        binding.notificationMasterRow.performClick();

        binding.notificationMasterRow.performClick();

        assertTrue(binding.notificationOrderUpdatesRow.isEnabled());
        assertTrue(binding.notificationDeliveryRemindersRow.isEnabled());
    }

    @Test
    public void theSystemRowOpensTheAppNotificationSettings() {
        FragmentNotificationSettingsBinding binding = bind(NotificationType.Audience.OWNER);

        binding.notificationSystemRow.performClick();

        assertEquals(1, systemOpened.get());
    }

    @Test
    public void theSystemIntentTargetsThisAppsNotificationSettings() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();

        Intent intent = SystemNotificationSettings.intent(activity);

        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.getAction());
        assertEquals(activity.getPackageName(), intent.getStringExtra(Settings.EXTRA_APP_PACKAGE));
    }
}
