package com.h2ok.prannsss.app.ui.auth;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import org.junit.Test;

public class AuthGateTest {

    private static UserProfile profile(Role role, boolean onboarded) {
        return UserProfile.builder().uid("u").role(role).fullName("Maria").email("m@x.com")
                .onboardingComplete(onboarded).build();
    }

    @Test
    public void signedOutFirstRunShowsIntro() {
        assertEquals(AuthDestination.INTRO, AuthGate.forSignedOut(false));
    }

    @Test
    public void signedOutAfterIntroShowsSignIn() {
        assertEquals(AuthDestination.SIGN_IN, AuthGate.forSignedOut(true));
    }

    @Test
    public void ownerGoesToOwnerHomeEvenWithoutOnboarding() {
        assertEquals(AuthDestination.OWNER_HOME, AuthGate.forProfile(profile(Role.OWNER, false)));
    }

    @Test
    public void buyerNotOnboardedGoesToOnboarding() {
        assertEquals(AuthDestination.ONBOARDING, AuthGate.forProfile(profile(Role.BUYER, false)));
    }

    @Test
    public void buyerOnboardedGoesToBuyerHome() {
        assertEquals(AuthDestination.BUYER_HOME, AuthGate.forProfile(profile(Role.BUYER, true)));
    }
}
