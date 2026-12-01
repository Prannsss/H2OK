package com.h2ok.prannsss.app.ui.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class OnboardingViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeNetworkStatus network;
    private OnboardingViewModel vm;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        users = new FakeUserRepository();
        network = new FakeNetworkStatus();
        auth.setSignedIn("u", "m@x.com");
        users.setProfile(UserProfile.builder().uid("u").role(Role.BUYER)
                .fullName("Maria Santos").email("m@x.com").build());
        vm = new OnboardingViewModel(auth, users, network);
        vm.getSuggestedName().observeForever((Observer<String>) s -> { });
    }

    private void submitValid(boolean consent) {
        vm.submit("Maria Santos", "0917 123 4567", "12 Mabini St", "Poblacion", "Cebu City",
                "blue gate", consent);
    }

    @Test
    public void suggestsNameFromGoogleProfile() {
        assertEquals("Maria Santos", vm.getSuggestedName().getValue());
    }

    @Test
    public void startsOnAboutStepWithNoErrors() {
        assertEquals(Integer.valueOf(OnboardingViewModel.STEP_ABOUT), vm.getStep().getValue());
        assertTrue(vm.getErrors().getValue().isEmpty());
    }

    @Test
    public void aboutStepRequiresNameAndMobile() {
        vm.continueFromAbout(" ", "");
        OnboardingErrors errors = vm.getErrors().getValue();
        assertEquals(OnboardingErrors.Problem.REQUIRED, errors.get(OnboardingErrors.Field.NAME));
        assertEquals(OnboardingErrors.Problem.REQUIRED, errors.get(OnboardingErrors.Field.MOBILE));
        assertEquals(Integer.valueOf(OnboardingViewModel.STEP_ABOUT), vm.getStep().getValue());
    }

    @Test
    public void aboutStepRejectsLandline() {
        vm.continueFromAbout("Maria", "(02) 8123 4567");
        assertEquals(OnboardingErrors.Problem.INVALID,
                vm.getErrors().getValue().get(OnboardingErrors.Field.MOBILE));
    }

    @Test
    public void validAboutAdvancesAndBackReturns() {
        vm.continueFromAbout("Maria", "0917 123 4567");
        assertEquals(Integer.valueOf(OnboardingViewModel.STEP_ADDRESS), vm.getStep().getValue());
        assertTrue(vm.back());
        assertEquals(Integer.valueOf(OnboardingViewModel.STEP_ABOUT), vm.getStep().getValue());
        assertEquals(false, vm.back());
    }

    @Test
    public void submitRequiresAddressFieldsAndConsent() {
        vm.submit("Maria", "0917 123 4567", "", " ", "", "", false);
        OnboardingErrors errors = vm.getErrors().getValue();
        assertNotNull(errors.get(OnboardingErrors.Field.LINE));
        assertNotNull(errors.get(OnboardingErrors.Field.BARANGAY));
        assertNotNull(errors.get(OnboardingErrors.Field.CITY));
        assertNotNull(errors.get(OnboardingErrors.Field.CONSENT));
        assertNull(vm.getSubmitState().getValue());
    }

    @Test
    public void submitWithoutConsentIsBlocked() {
        submitValid(false);
        assertNotNull(vm.getErrors().getValue().get(OnboardingErrors.Field.CONSENT));
        assertNull(vm.getSubmitState().getValue());
    }

    @Test
    public void invalidAboutSendsFormBackToStepOne() {
        vm.submit("", "0917 123 4567", "a", "b", "c", "", true);
        assertEquals(Integer.valueOf(OnboardingViewModel.STEP_ABOUT), vm.getStep().getValue());
        assertNull(vm.getSubmitState().getValue());
    }

    @Test
    public void submitSuccessSavesAndRoutesToBuyerHome() {
        submitValid(true);
        UiState<AuthDestination> state = vm.getSubmitState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals(AuthDestination.BUYER_HOME, state.getData());
        assertEquals("12 Mabini St", users.getLastOnboardingAddress().getLine());
        assertEquals("blue gate", users.getLastOnboardingAddress().getLandmark());
        assertTrue(users.getLastOnboardingAddress().isDefault());
    }

    @Test
    public void submitOfflineShowsNetworkError() {
        users.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        submitValid(true);
        UiState<AuthDestination> state = vm.getSubmitState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());
    }

    @Test
    public void retryAfterOfflineSucceeds() {
        users.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        submitValid(true);
        users.setFailure(null);
        submitValid(true);
        assertEquals(AuthDestination.BUYER_HOME, vm.getSubmitState().getValue().getData());
    }

    @Test
    public void offlineSubmitFailsImmediatelyWithoutWriting() {
        network.setOnline(false);
        submitValid(true);
        UiState<AuthDestination> state = vm.getSubmitState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());
        assertNull(users.getLastOnboardingAddress());
        assertEquals(AppError.Kind.NETWORK, vm.getSubmitErrors().getValue().peek().getKind());

        network.setOnline(true);
        submitValid(true);
        assertEquals(AuthDestination.BUYER_HOME, vm.getSubmitState().getValue().getData());
    }

    @Test
    public void submitErrorIsDeliveredOnlyOnce() {
        users.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        submitValid(true);
        ConsumableEvent<AppError> event = vm.getSubmitErrors().getValue();
        assertNotNull(event.consume());
        assertNull(event.consume());
    }

    @Test
    public void validationProblemsDoNotProduceSubmitErrors() {
        vm.submit("Maria", "0917 123 4567", "", "", "", "", false);
        assertNull(vm.getSubmitErrors().getValue());
    }

    @Test
    public void overlongNameIsRejectedOnTheAboutStep() {
        vm.continueFromAbout("x".repeat(61), "0917 123 4567");
        assertEquals(OnboardingErrors.Problem.TOO_LONG,
                vm.getErrors().getValue().get(OnboardingErrors.Field.NAME));
    }

    @Test
    public void useDifferentAccountSignsOutAndAsksToRestartOnce() {
        vm.useDifferentAccount();
        assertEquals(1, auth.getSignOutCount());
        ConsumableEvent<Boolean> event = vm.getSignedOut().getValue();
        assertNotNull(event.consume());
        assertNull(event.consume());
    }

    @Test
    public void submitWhenSignedOutFails() {
        auth.signOut();
        submitValid(true);
        assertEquals(AppError.Kind.NOT_SIGNED_IN,
                vm.getSubmitState().getValue().getError().getKind());
    }

    private UserProfile saved() {
        return users.observeProfile("u").getValue().getValue();
    }

    @Test
    public void savesNameInTitleCaseWithCleanSpacing() {
        vm.submit("  maria   dela  cruz ", "0917 123 4567", "12 Mabini St", "Poblacion",
                "Cebu City", "", true);
        assertEquals("Maria Dela Cruz", saved().getFullName());
    }

    @Test
    public void savesAddressLinesWithCleanSpacingAndNoLineBreaks() {
        vm.submit("Maria", "0917 123 4567", "  12   Mabini\n St ", " Poblacion  Uno ",
                "  Cebu   City", " blue\n  gate  ", true);
        assertEquals("12 Mabini St", users.getLastOnboardingAddress().getLine());
        assertEquals("Poblacion Uno", users.getLastOnboardingAddress().getBarangay());
        assertEquals("Cebu City", users.getLastOnboardingAddress().getCity());
        assertEquals("blue gate", users.getLastOnboardingAddress().getLandmark());
    }

    @Test
    public void savesMobileAsE164FromEveryFlexibleForm() {
        String[] forms = {"+63 912 345 6789", "+639123456789", "63 912 345 6789",
            "0912 345 6789", "912-345-6789"};
        for (String form : forms) {
            vm.submit("Maria", form, "a", "b", "c", "", true);
            assertEquals(form, "+639123456789", saved().getMobile().e164());
        }
    }

    @Test
    public void incompleteMobileTypedInTheFieldIsInvalid() {
        vm.continueFromAbout("Maria", "+639123");
        assertEquals(OnboardingErrors.Problem.INVALID,
                vm.getErrors().getValue().get(OnboardingErrors.Field.MOBILE));
    }
}
