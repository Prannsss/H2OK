package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentNotificationSettingsBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerSettingsBinding;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.ui.common.settings.NotificationSettingsScreen;
import com.h2ok.prannsss.app.ui.common.settings.NotificationSettingsViewModel;

import dagger.hilt.android.testing.HiltTestApplication;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

import static org.robolectric.Shadows.shadowOf;

/** Previews of the Notifications screen and of the owner Settings screen with its Vibration row. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h780dp-xxhdpi", application = HiltTestApplication.class)
public class SettingsSwitchesPreviewTest {

    private static final float BIG_FONT_SCALE = 2.0f;

    @Test
    public void notificationsOwnerLight() throws Exception {
        renderNotifications("", "settings_notifications_light", NotificationType.Audience.OWNER, false);
    }

    @Test
    public void notificationsOwnerDark() throws Exception {
        renderNotifications("+night", "settings_notifications_dark", NotificationType.Audience.OWNER, false);
    }

    @Test
    public void notificationsBuyerLight() throws Exception {
        renderNotifications("", "settings_notifications_buyer_light", NotificationType.Audience.BUYER, false);
    }

    @Test
    public void notificationsMasterOffLight() throws Exception {
        renderNotifications("", "settings_notifications_off_light", NotificationType.Audience.OWNER, true);
    }

    @Test
    public void notificationsFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderNotifications("", "settings_notifications_font200_light", NotificationType.Audience.OWNER, false);
    }

    @Test
    public void ownerSettingsWithVibrationLight() throws Exception {
        renderOwnerSettings("", "owner_settings_vibration_light");
    }

    @Test
    public void ownerSettingsWithVibrationFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderOwnerSettings("", "owner_settings_vibration_font200_light");
    }

    private void renderNotifications(String qualifiers, String name, NotificationType.Audience audience,
            boolean masterOff) throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentNotificationSettingsBinding binding = FragmentNotificationSettingsBinding.inflate(
                LayoutInflater.from(activity));
        FakeNotificationPrefs prefs = new FakeNotificationPrefs();
        if (masterOff) {
            prefs.setMasterEnabled(false);
        }
        NotificationSettingsScreen.bind(binding, new NotificationSettingsViewModel(prefs), startedOwner(), audience,
                () -> { });
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(activity), surface(activity), name);
        assertTrue(out.exists());
    }

    private void renderOwnerSettings(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentOwnerSettingsBinding binding = FragmentOwnerSettingsBinding.inflate(
                LayoutInflater.from(activity));
        binding.ownerSettingsVibrationRow.setSwitchChecked(true);
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(activity), surface(activity), name);
        assertTrue(out.exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    private static int width(Activity activity) {
        return activity.getResources().getDisplayMetrics().widthPixels;
    }

    private static int surface(Activity activity) {
        TypedValue value = new TypedValue();
        activity.getTheme().resolveAttribute(com.google.android.material.R.attr.colorSurface, value, true);
        return value.data;
    }

    private static LifecycleOwner startedOwner() {
        return new LifecycleOwner() {
            private final LifecycleRegistry registry = new LifecycleRegistry(this);

            {
                registry.setCurrentState(Lifecycle.State.RESUMED);
            }

            @NonNull
            @Override
            public Lifecycle getLifecycle() {
                return registry;
            }
        };
    }
}
