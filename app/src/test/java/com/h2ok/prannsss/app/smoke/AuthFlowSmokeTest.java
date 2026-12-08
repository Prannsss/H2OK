package com.h2ok.prannsss.app.smoke;

import static com.h2ok.prannsss.app.smoke.SmokeSupport.assertAt;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.controller;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.settle;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Intent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;

import androidx.navigation.NavController;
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
 * The first-run path on fakes: intro, then the sign-in screen, then onboarding steps 1, 2 and 3.
 * Repeated taps must not crash.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi", application = HiltTestApplication.class)
public class AuthFlowSmokeTest {

    private static final String UID = "new-user";
    private static final int MAX_INTRO_PAGES = 8;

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
        UserProfile fresh = UserProfile.builder().uid(UID).role(Role.BUYER).fullName("Maria Santos")
                .email("maria@example.com").onboardingComplete(false).build();
        ((FakeAuthRepository) auth).setProfileToReturn(fresh);
        ((FakeUserRepository) users).setProfile(fresh);
    }

    @After
    public void closeActivity() {
        if (activity != null) {
            activity.finish();
        }
    }

    private void launch(AuthDestination start) {
        Intent intent = AuthRouter.intentFor(ApplicationProvider.getApplicationContext(), start);
        activity = Robolectric.buildActivity(AuthActivity.class, intent).setup().get();
        settle();
    }

    @Test
    public void introThenSignInThenOnboardingStepOneAndTwo() {
        launch(AuthDestination.INTRO);
        NavController nav = controller(activity, R.id.authNavHost);
        assertAt(activity, nav, R.id.introFragment);

        View next = activity.findViewById(R.id.introNext);
        for (int page = 0; page < MAX_INTRO_PAGES
                && nav.getCurrentDestination().getId() == R.id.introFragment; page++) {
            next.performClick();
            settle();
        }
        assertAt(activity, nav, R.id.signInFragment);

        View signIn = activity.findViewById(R.id.signInButton);
        assertNotNull(signIn);
        signIn.performClick();
        settle();
        assertAt(activity, nav, R.id.onboardingFragment);

        View primary = activity.findViewById(R.id.onboardingPrimary);
        View aboutGroup = activity.findViewById(R.id.onboardingAboutGroup);
        View addressGroup = activity.findViewById(R.id.onboardingAddressGroup);
        assertEquals(View.VISIBLE, aboutGroup.getVisibility());
        ((EditText) activity.findViewById(R.id.onboardingName)).setText("Maria Santos");
        ((PhMobileField) activity.findViewById(R.id.onboardingMobileLayout))
                .setNumber(PhoneNumber.parse("0917 123 4567"));
        primary.performClick();
        settle();
        assertEquals(View.GONE, aboutGroup.getVisibility());
        assertEquals(View.VISIBLE, addressGroup.getVisibility());

        // Back from step 2 returns to step 1 without leaving onboarding.
        tap(activity, R.id.onboardingBack);
        assertEquals(View.VISIBLE, aboutGroup.getVisibility());
        assertAt(activity, nav, R.id.onboardingFragment);
        primary.performClick();
        settle();
        assertEquals(View.VISIBLE, addressGroup.getVisibility());

        // Step 2 continues to the new step 3, "Stay in the loop"; Back returns and Continue goes on again.
        View stayGroup = activity.findViewById(R.id.onboardingStayGroup);
        assertEquals(View.GONE, stayGroup.getVisibility());
        ((EditText) activity.findViewById(R.id.onboardingLine)).setText("12 Mabini St");
        ((EditText) activity.findViewById(R.id.onboardingBarangay)).setText("Poblacion");
        ((EditText) activity.findViewById(R.id.onboardingCity)).setText("Cebu City");
        ((CheckBox) activity.findViewById(R.id.onboardingConsent)).setChecked(true);
        primary.performClick();
        settle();
        assertEquals(View.VISIBLE, stayGroup.getVisibility());
        assertEquals(View.GONE, addressGroup.getVisibility());
        tap(activity, R.id.onboardingBack);
        assertEquals(View.VISIBLE, addressGroup.getVisibility());
        primary.performClick();
        settle();
        assertEquals(View.VISIBLE, stayGroup.getVisibility());
        assertAt(activity, nav, R.id.onboardingFragment);

        // Finish saves the profile and leaves onboarding without crashing, even when tapped twice.
        SmokeNetwork.goOnline();
        primary.performClick();
        primary.performClick();
        settle();
        assertNotNull(((FakeUserRepository) users).getLastOnboardingAddress());
    }

    @Test
    public void skippingTheIntroAndDoubleTappingSignInDoesNotCrash() {
        launch(AuthDestination.INTRO);
        NavController nav = controller(activity, R.id.authNavHost);
        View skip = activity.findViewById(R.id.introSkip);
        skip.performClick();
        skip.performClick();
        assertAt(activity, nav, R.id.signInFragment);
        View signIn = activity.findViewById(R.id.signInButton);
        signIn.performClick();
        signIn.performClick();
        settle();
        assertAt(activity, nav, R.id.onboardingFragment);
    }

    @Test
    public void onboardingOpensDirectlyWhenSignedInWithoutAProfile() {
        launch(AuthDestination.ONBOARDING);
        assertAt(activity, controller(activity, R.id.authNavHost), R.id.onboardingFragment);
    }

    @Test
    public void signInOpensDirectlyAfterTheIntroWasSeen() {
        launch(AuthDestination.SIGN_IN);
        assertAt(activity, controller(activity, R.id.authNavHost), R.id.signInFragment);
    }
}
