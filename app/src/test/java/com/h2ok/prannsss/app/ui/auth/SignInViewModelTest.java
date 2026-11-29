package com.h2ok.prannsss.app.ui.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeGoogleIdTokenProvider;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class SignInViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();
    private FakeAuthRepository auth;
    private FakeGoogleIdTokenProvider tokens;
    private SignInViewModel vm;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        tokens = new FakeGoogleIdTokenProvider();
        vm = new SignInViewModel(auth, tokens);
    }

    private static UserProfile profile(Role role, boolean onboarded) {
        return UserProfile.builder().uid("u").role(role).fullName("Maria").email("m@x.com")
                .onboardingComplete(onboarded).build();
    }

    @Test
    public void startsIdle() {
        assertNull(vm.getState().getValue());
    }

    @Test
    public void newBuyerRoutesToOnboarding() {
        auth.setProfileToReturn(profile(Role.BUYER, false));
        vm.signIn(context);
        assertEquals("token", auth.getLastIdToken());
        assertEquals(AuthDestination.ONBOARDING, vm.getState().getValue().getData());
    }

    @Test
    public void successNavigationIsDeliveredOnlyOnce() {
        auth.setProfileToReturn(profile(Role.BUYER, true));
        assertNull(vm.getNavigation().getValue());
        vm.signIn(context);
        ConsumableEvent<AuthDestination> event = vm.getNavigation().getValue();
        assertEquals(AuthDestination.BUYER_HOME, event.consume());
        assertNull(event.consume());
    }

    @Test
    public void failedSignInDoesNotNavigate() {
        tokens.setError(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        vm.signIn(context);
        assertNull(vm.getNavigation().getValue());
    }

    @Test
    public void returningBuyerRoutesToBuyerHome() {
        auth.setProfileToReturn(profile(Role.BUYER, true));
        vm.signIn(context);
        assertEquals(AuthDestination.BUYER_HOME, vm.getState().getValue().getData());
    }

    @Test
    public void ownerRoutesToOwnerHome() {
        auth.setProfileToReturn(profile(Role.OWNER, false));
        vm.signIn(context);
        assertEquals(AuthDestination.OWNER_HOME, vm.getState().getValue().getData());
    }

    @Test
    public void cancelReturnsToIdleSilently() {
        tokens.setError(AppError.of(AppError.Kind.CANCELLED, "cancelled"));
        vm.signIn(context);
        assertNull(vm.getState().getValue());
        assertEquals(0, auth.getSignOutCount());
    }

    @Test
    public void noGoogleAccountShowsNoAccountMessage() {
        tokens.setError(AppError.of(AppError.Kind.NOT_FOUND, "none"));
        vm.signIn(context);
        UiState<AuthDestination> state = vm.getState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(R.string.auth_error_no_google_account,
                ErrorMessages.signInMessageFor(state.getError()));
    }

    @Test
    public void offlineFirebaseShowsNeedsInternet() {
        auth.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        vm.signIn(context);
        UiState<AuthDestination> state = vm.getState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(R.string.error_needs_internet, ErrorMessages.signInMessageFor(state.getError()));
    }

    @Test
    public void otherFailureShowsGenericAndRetrySucceeds() {
        tokens.setError(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        vm.signIn(context);
        assertEquals(R.string.error_generic,
                ErrorMessages.signInMessageFor(vm.getState().getValue().getError()));

        tokens.setError(null);
        auth.setProfileToReturn(profile(Role.BUYER, true));
        vm.signIn(context);
        assertEquals(AuthDestination.BUYER_HOME, vm.getState().getValue().getData());
        assertEquals(2, tokens.getCalls());
    }
}
