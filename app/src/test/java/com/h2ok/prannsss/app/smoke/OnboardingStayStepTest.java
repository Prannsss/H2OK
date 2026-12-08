package com.h2ok.prannsss.app.smoke;

import static com.h2ok.prannsss.app.smoke.SmokeSupport.settle;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationPrefsMirror;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.NotificationPrefsMirror;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.previews.NoMotionRule;
import com.h2ok.prannsss.app.ui.auth.AuthActivity;
import com.h2ok.prannsss.app.ui.auth.AuthDestination;
import com.h2ok.prannsss.app.ui.auth.AuthRouter;
import com.h2ok.prannsss.app.ui.components.PhMobileField;
import com.h2ok.prannsss.app.ui.components.SwitchRowView;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import javax.inject.Inject;

/** Onboarding step 3, "Stay in the loop": the email switch, the permission button and Finish. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi", application = HiltTestApplication.class)
public class OnboardingStayStepTest {

    private static final String UID = "new-user";

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    AuthRepository auth;

    @Inject
    UserRepository users;

    @Inject
    NotificationPrefs prefs;

    @Inject
    NotificationPrefsMirror mirror;

    private AuthActivity activity;

    @Before
    public void inject() {
        hiltRule.inject();
        SmokeNetwork.goOnline();
        UserProfile fresh = UserProfile.builder().uid(UID).role(Role.BUYER).fullName("Maria Santos")
                .email("maria@example.com").onboardingComplete(false).build();
        ((FakeAuthRepository) auth).setSignedIn(UID, "maria@example.com");
        ((FakeAuthRepository) auth).setProfileToReturn(fresh);
        ((FakeUserRepository) users).setProfile(fresh);
    }

    @After
    public void closeActivity() {
        if (activity != null) {
            activity.finish();
        }
    }

    private void launchOnboarding() {
        Intent intent = AuthRouter.intentFor(ApplicationProvider.getApplicationContext(),
                AuthDestination.ONBOARDING);
        activity = Robolectric.buildActivity(AuthActivity.class, intent).setup().get();
        settle();
    }

    private void goToStepThree() {
        ((EditText) activity.findViewById(R.id.onboardingName)).setText("Maria Santos");
        ((PhMobileField) activity.findViewById(R.id.onboardingMobileLayout))
                .setNumber(PhoneNumber.parse("0917 123 4567"));
        tap(activity, R.id.onboardingPrimary);
        ((EditText) activity.findViewById(R.id.onboardingLine)).setText("12 Mabini St");
        ((EditText) activity.findViewById(R.id.onboardingBarangay)).setText("Poblacion");
        ((EditText) activity.findViewById(R.id.onboardingCity)).setText("Cebu City");
        ((CheckBox) activity.findViewById(R.id.onboardingConsent)).setChecked(true);
        tap(activity, R.id.onboardingPrimary);
    }

    @Test
    public void stepTwoNowContinuesToStepThreeInsteadOfFinishing() {
        launchOnboarding();
        goToStepThree();

        assertEquals(View.GONE, activity.findViewById(R.id.onboardingAddressGroup).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.onboardingStayGroup).getVisibility());
        assertNull(((FakeUserRepository) users).getLastOnboardingAddress());
    }

    @Test
    public void stepTwoWithMissingConsentStaysOnStepTwo() {
        launchOnboarding();
        goToStepThree();
        tap(activity, R.id.onboardingBack);
        ((CheckBox) activity.findViewById(R.id.onboardingConsent)).setChecked(false);

        tap(activity, R.id.onboardingPrimary);

        assertEquals(View.VISIBLE, activity.findViewById(R.id.onboardingAddressGroup).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.onboardingStayGroup).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.onboardingConsentError).getVisibility());
    }

    @Test
    public void theEmailSwitchStartsOn() {
        launchOnboarding();
        goToStepThree();

        assertTrue(((SwitchRowView) activity.findViewById(R.id.onboardingEmailRow)).isSwitchChecked());
    }

    @Test
    public void theHeaderCountsThreeSteps() {
        launchOnboarding();
        goToStepThree();

        assertEquals(activity.getString(R.string.auth_step_progress, 3, 3),
                ((android.widget.TextView) activity.findViewById(R.id.stepLabel)).getText().toString());
    }

    @Test
    public void backFromStepThreeReturnsToTheAddress() {
        launchOnboarding();
        goToStepThree();

        tap(activity, R.id.onboardingBack);

        assertEquals(View.VISIBLE, activity.findViewById(R.id.onboardingAddressGroup).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.onboardingStayGroup).getVisibility());
        assertEquals("12 Mabini St",
                ((EditText) activity.findViewById(R.id.onboardingLine)).getText().toString());
    }

    @Test
    public void finishSavesTheProfileAndKeepsBothEmailsOnByDefault() {
        launchOnboarding();
        goToStepThree();

        tap(activity, R.id.onboardingPrimary);

        assertNotNull(((FakeUserRepository) users).getLastOnboardingAddress());
        assertTrue(prefs.getSettings().isEmailEnabled(EmailType.ON_THE_WAY));
        assertTrue(prefs.getSettings().isEmailEnabled(EmailType.DELIVERED));
        assertNotNull(((FakeNotificationPrefsMirror) mirror).get(UID));
    }

    @Test
    public void turningTheEmailSwitchOffSavesBothEmailsOffAndMirrorsThem() {
        launchOnboarding();
        goToStepThree();
        activity.findViewById(R.id.onboardingEmailRow).performClick();
        settle();
        assertFalse(((SwitchRowView) activity.findViewById(R.id.onboardingEmailRow)).isSwitchChecked());

        tap(activity, R.id.onboardingPrimary);

        assertFalse(prefs.getSettings().isEmailEnabled(EmailType.ON_THE_WAY));
        assertFalse(prefs.getSettings().isEmailEnabled(EmailType.DELIVERED));
        assertFalse(((FakeNotificationPrefsMirror) mirror).get(UID).isEmailEnabled(EmailType.DELIVERED));
    }

    @Test
    public void theEmailChoiceSurvivesGoingBackAndForward() {
        launchOnboarding();
        goToStepThree();
        activity.findViewById(R.id.onboardingEmailRow).performClick();
        tap(activity, R.id.onboardingBack);

        tap(activity, R.id.onboardingPrimary);

        assertFalse(((SwitchRowView) activity.findViewById(R.id.onboardingEmailRow)).isSwitchChecked());
    }

    @Test
    public void thePermissionButtonShowsOnAndroid13UntilTheNotificationPermissionIsGranted() {
        Application app = ApplicationProvider.getApplicationContext();
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        launchOnboarding();
        goToStepThree();

        View button = activity.findViewById(R.id.onboardingNotificationsButton);
        assertEquals(View.VISIBLE, button.getVisibility());
        // Asking opens the system dialog; a double tap must not crash.
        button.performClick();
        button.performClick();
        settle();
        assertEquals(View.VISIBLE, button.getVisibility());
    }

    @Test
    public void thePermissionButtonIsHiddenOnceTheNotificationPermissionIsGranted() {
        Application app = ApplicationProvider.getApplicationContext();
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        launchOnboarding();
        goToStepThree();

        assertEquals(View.GONE, activity.findViewById(R.id.onboardingNotificationsButton).getVisibility());
    }

    private static void assertNull(Object value) {
        org.junit.Assert.assertNull(value);
    }
}
