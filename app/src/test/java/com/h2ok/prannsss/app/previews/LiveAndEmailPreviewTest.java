package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentAuthOnboardingBinding;
import com.h2ok.prannsss.app.databinding.FragmentNotificationSettingsBinding;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.ui.common.settings.NotificationSettingsScreen;
import com.h2ok.prannsss.app.ui.common.settings.NotificationSettingsViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

/**
 * Stage 8d previews: Settings > Notifications with the buyer's Email section and the owner's live
 * switch, and onboarding step 3, in light, dark and 200% font.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h780dp-xxhdpi")
public class LiveAndEmailPreviewTest {

    private static final float BIG_FONT_SCALE = 2.0f;

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Test
    public void notificationsBuyerWithEmailLight() throws Exception {
        renderNotifications("", "settings_notifications_buyer_email_light", NotificationType.Audience.BUYER, false);
    }

    @Test
    public void notificationsBuyerWithEmailDark() throws Exception {
        renderNotifications("+night", "settings_notifications_buyer_email_dark", NotificationType.Audience.BUYER,
                false);
    }

    @Test
    public void notificationsBuyerWithEmailFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderNotifications("", "settings_notifications_buyer_email_font200_light",
                NotificationType.Audience.BUYER, false);
    }

    @Test
    public void notificationsBuyerMasterOffEmailStaysOnLight() throws Exception {
        renderNotifications("", "settings_notifications_buyer_email_master_off_light",
                NotificationType.Audience.BUYER, true);
    }

    @Test
    public void notificationsOwnerWithLiveSwitchLight() throws Exception {
        renderNotifications("", "settings_notifications_owner_live_light", NotificationType.Audience.OWNER, false);
    }

    @Test
    public void notificationsOwnerWithLiveSwitchDark() throws Exception {
        renderNotifications("+night", "settings_notifications_owner_live_dark", NotificationType.Audience.OWNER,
                false);
    }

    @Test
    public void notificationsOwnerWithLiveSwitchFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderNotifications("", "settings_notifications_owner_live_font200_light",
                NotificationType.Audience.OWNER, false);
    }

    @Test
    public void onboardingStep3Light() throws Exception {
        renderStep3("", "auth_onboarding_step3_light");
    }

    @Test
    public void onboardingStep3Dark() throws Exception {
        renderStep3("+night", "auth_onboarding_step3_dark");
    }

    @Test
    public void onboardingStep3Font200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderStep3("", "auth_onboarding_step3_font200_light");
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
        prefs.setEmailEnabled(EmailType.DELIVERED, false);
        NotificationSettingsScreen.bind(binding, new NotificationSettingsViewModel(prefs), startedOwner(), audience,
                () -> { });
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(activity), surface(activity), name);
        assertTrue(out.exists());
    }

    private void renderStep3(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        FragmentAuthOnboardingBinding binding = FragmentAuthOnboardingBinding.inflate(
                LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        binding.onboardingHeader.setStep(3, 3, activity.getString(R.string.auth_onboarding_stay_title));
        binding.onboardingAboutGroup.setVisibility(View.GONE);
        binding.onboardingAddressGroup.setVisibility(View.GONE);
        binding.onboardingStayGroup.setVisibility(View.VISIBLE);
        binding.onboardingBack.setVisibility(View.VISIBLE);
        binding.onboardingPrimary.setText(R.string.auth_finish);
        binding.onboardingEmailRow.setSwitchChecked(true);
        // Shown as on Android 13 and later, where the permission exists.
        binding.onboardingNotificationsButton.setVisibility(View.VISIBLE);
        shadowOf(Looper.getMainLooper()).idle();
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int height = activity.getResources().getDisplayMetrics().heightPixels;
        View root = binding.getRoot();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        File out = PreviewRenderer.render(root, width, height, surface(activity), name);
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
