package com.h2ok.prannsss.app.ui.auth;

import com.h2ok.prannsss.app.notifications.push.PushSignOutStep;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class LauncherViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private PushSignOutStep pushStep = Runnable::run;
    private final Observer<UiState<AuthDestination>> noop = s -> { };

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        users = new FakeUserRepository();
    }

    private LauncherViewModel create(boolean introSeen) {
        LauncherViewModel vm = new LauncherViewModel(auth, users, new FakeIntroSeenStore(introSeen), pushStep);
        vm.getState().observeForever(noop);
        return vm;
    }

    private static UserProfile profile(Role role, boolean onboarded) {
        return UserProfile.builder().uid("u").role(role).fullName("Maria").email("m@x.com")
                .onboardingComplete(onboarded).build();
    }

    @Test
    public void signedOutFirstRunRoutesToIntro() {
        LauncherViewModel vm = create(false);
        assertEquals(AuthDestination.INTRO, vm.getState().getValue().getData());
        assertFalse(vm.isDeciding());
    }

    @Test
    public void signedOutAfterIntroRoutesToSignIn() {
        assertEquals(AuthDestination.SIGN_IN, create(true).getState().getValue().getData());
    }

    @Test
    public void ownerRoutesToOwnerHome() {
        auth.setSignedIn("u", "o@x.com");
        users.setProfile(profile(Role.OWNER, false));
        assertEquals(AuthDestination.OWNER_HOME, create(true).getState().getValue().getData());
    }

    @Test
    public void buyerNotOnboardedRoutesToOnboarding() {
        auth.setSignedIn("u", "m@x.com");
        users.setProfile(profile(Role.BUYER, false));
        assertEquals(AuthDestination.ONBOARDING, create(true).getState().getValue().getData());
    }

    @Test
    public void buyerDoneRoutesToBuyerHome() {
        auth.setSignedIn("u", "m@x.com");
        users.setProfile(profile(Role.BUYER, true));
        assertEquals(AuthDestination.BUYER_HOME, create(true).getState().getValue().getData());
    }

    @Test
    public void staysDecidingUntilProfileArrives() {
        auth.setSignedIn("u", "m@x.com");
        LauncherViewModel vm = create(true);
        assertTrue(vm.isDeciding());
        users.setProfile(profile(Role.BUYER, true));
        assertFalse(vm.isDeciding());
    }

    @Test
    public void networkErrorShowsErrorAndRetryRecovers() {
        auth.setSignedIn("u", "m@x.com");
        users.emitError("u", AppError.of(AppError.Kind.NETWORK, "offline"));
        LauncherViewModel vm = create(true);
        UiState<AuthDestination> state = vm.getState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());

        users.setProfile(profile(Role.BUYER, true));
        vm.retry();
        assertEquals(AuthDestination.BUYER_HOME, vm.getState().getValue().getData());
    }

    @Test
    public void missingProfileSignsOutAndRoutesToSignIn() {
        auth.setSignedIn("u", "m@x.com");
        users.emitError("u", AppError.of(AppError.Kind.NOT_FOUND, "none"));
        LauncherViewModel vm = create(true);
        assertEquals(1, auth.getSignOutCount());
        assertNull(auth.currentUid());
        assertEquals(AuthDestination.SIGN_IN, vm.getState().getValue().getData());
    }

    @Test
    public void signOutFromErrorRoutesToSignIn() {
        auth.setSignedIn("u", "m@x.com");
        users.emitError("u", AppError.of(AppError.Kind.UNKNOWN, "boom"));
        LauncherViewModel vm = create(true);
        vm.signOut();
        assertEquals(AuthDestination.SIGN_IN, vm.getState().getValue().getData());
    }

    @Test
    public void signOutFromErrorRemovesThePushRegistrationWhileStillSignedIn() {
        auth.setSignedIn("u", "m@x.com");
        users.emitError("u", AppError.of(AppError.Kind.UNKNOWN, "boom"));
        List<String> uidAtPushStep = new ArrayList<>();
        pushStep = proceed -> {
            uidAtPushStep.add(auth.currentUid());
            proceed.run();
        };
        LauncherViewModel vm = create(true);
        vm.signOut();
        assertEquals(List.of("u"), uidAtPushStep);
        assertNull(auth.currentUid());
        assertEquals(AuthDestination.SIGN_IN, vm.getState().getValue().getData());
    }
}
