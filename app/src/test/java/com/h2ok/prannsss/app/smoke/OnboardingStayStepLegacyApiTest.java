package com.h2ok.prannsss.app.smoke;

import static com.h2ok.prannsss.app.smoke.SmokeSupport.settle;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Intent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.previews.NoMotionRule;
import com.h2ok.prannsss.app.ui.auth.AuthActivity;
import com.h2ok.prannsss.app.ui.auth.AuthDestination;
import com.h2ok.prannsss.app.ui.auth.AuthRouter;
import com.h2ok.prannsss.app.ui.components.PhMobileField;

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

/**
 * Onboarding step 3 on Android 12, which has no notification permission: the "Turn on notifications"
 * button must not appear, and Finish still works.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31, qualifiers = "w360dp-h800dp-xxhdpi", application = HiltTestApplication.class)
public class OnboardingStayStepLegacyApiTest {

    private static final String UID = "new-user";

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    AuthRepository auth;

    @Inject
    UserRepository users;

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

    @Test
    public void belowAndroid13ThePermissionButtonIsHiddenAndFinishWorks() {
        Intent intent = AuthRouter.intentFor(ApplicationProvider.getApplicationContext(),
                AuthDestination.ONBOARDING);
        activity = Robolectric.buildActivity(AuthActivity.class, intent).setup().get();
        settle();
        ((EditText) activity.findViewById(R.id.onboardingName)).setText("Maria Santos");
        ((PhMobileField) activity.findViewById(R.id.onboardingMobileLayout))
                .setNumber(PhoneNumber.parse("0917 123 4567"));
        tap(activity, R.id.onboardingPrimary);
        ((EditText) activity.findViewById(R.id.onboardingLine)).setText("12 Mabini St");
        ((EditText) activity.findViewById(R.id.onboardingBarangay)).setText("Poblacion");
        ((EditText) activity.findViewById(R.id.onboardingCity)).setText("Cebu City");
        ((CheckBox) activity.findViewById(R.id.onboardingConsent)).setChecked(true);
        tap(activity, R.id.onboardingPrimary);

        assertEquals(View.VISIBLE, activity.findViewById(R.id.onboardingStayGroup).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.onboardingNotificationsButton).getVisibility());

        tap(activity, R.id.onboardingPrimary);

        assertNotNull(((FakeUserRepository) users).getLastOnboardingAddress());
    }
}
