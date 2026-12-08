package com.h2ok.prannsss.app.ui.buyer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeGoogleIdTokenProvider;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.validation.ProfileRules;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class ProfileViewModelTest {

    private static final String UID = "uid1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeAddressRepository addresses;
    private FakeGoogleIdTokenProvider tokens;
    private FakeNetworkStatus network;
    private final Context context = mock(Context.class);
    private ProfileViewModel viewModel;
    private final List<ProfileEvent> events = new ArrayList<>();
    private UiState<UserProfile> profileState;
    private UiState<List<Address>> addressState;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        users = new FakeUserRepository();
        users.setProfile(UserProfile.builder().uid(UID).role(Role.BUYER).fullName("Maria Santos")
                .email("maria@example.com").mobile(PhoneNumber.parse("0917 123 4567"))
                .onboardingComplete(true).build());
        addresses = new FakeAddressRepository();
        tokens = new FakeGoogleIdTokenProvider();
        network = new FakeNetworkStatus();
        viewModel = new ProfileViewModel(auth, users, addresses, tokens, network, Runnable::run);
        Observer<UiState<UserProfile>> profileObserver = state -> profileState = state;
        viewModel.getProfileState().observeForever(profileObserver);
        Observer<UiState<List<Address>>> addressObserver = state -> addressState = state;
        viewModel.getAddressesState().observeForever(addressObserver);
        viewModel.getEvents().observeForever(event -> events.add(event.consume()));
    }

    private static Address address(String line) {
        return Address.builder().line(line).barangay("Brgy 1").city("Manila").build();
    }

    private void addTwoAddresses() {
        addresses.save(UID, address("1 Rizal St"), r -> { });
        addresses.save(UID, address("2 Mabini St"), r -> { });
    }

    @Test
    public void loadsProfile() {
        assertEquals(UiState.Status.SUCCESS, profileState.getStatus());
        assertEquals("Maria Santos", profileState.getData().getFullName());
    }

    @Test
    public void profileErrorIsShownAndRetryReloads() {
        users.emitError(UID, AppError.of(AppError.Kind.NETWORK, "offline"));
        assertEquals(UiState.Status.ERROR, profileState.getStatus());
        assertEquals(AppError.Kind.NETWORK, profileState.getError().getKind());
        users.setProfile(UserProfile.builder().uid(UID).role(Role.BUYER).fullName("Maria")
                .email("m@x.com").build());
        viewModel.retry();
        assertEquals(UiState.Status.SUCCESS, profileState.getStatus());
    }

    @Test
    public void signedOutUserSeesNotSignedInError() {
        FakeAuthRepository signedOut = new FakeAuthRepository();
        ProfileViewModel vm = new ProfileViewModel(signedOut, users, addresses, tokens, network, Runnable::run);
        List<UiState<UserProfile>> seen = new ArrayList<>();
        vm.getProfileState().observeForever(seen::add);
        assertEquals(AppError.Kind.NOT_SIGNED_IN, seen.get(seen.size() - 1).getError().getKind());
    }

    @Test
    public void validNameIsSaved() {
        assertNull(viewModel.saveFullName("  Maria Clara  "));
        assertEquals("Maria Clara", profileState.getData().getFullName());
    }

    @Test
    public void emptyNameIsRejectedAndNotSaved() {
        assertEquals(ProfileFieldError.NAME_EMPTY, viewModel.saveFullName("   "));
        assertEquals("Maria Santos", profileState.getData().getFullName());
    }

    @Test
    public void overlongNameIsRejected() {
        String longName = "x".repeat(ProfileRules.MAX_NAME_LENGTH + 1);
        assertEquals(ProfileFieldError.NAME_TOO_LONG, viewModel.saveFullName(longName));
    }

    @Test
    public void validMobileIsSavedInAnyFormat() {
        assertNull(viewModel.saveMobile("+63 918 765 4321"));
        assertEquals("+63 918 765 4321", profileState.getData().getMobile().display());
    }

    @Test
    public void invalidMobileGivesInlineError() {
        assertEquals(ProfileFieldError.MOBILE_INVALID, viewModel.saveMobile("12345"));
        assertEquals(ProfileFieldError.MOBILE_INVALID, viewModel.saveMobile("028123456"));
        assertEquals("+63 917 123 4567", profileState.getData().getMobile().display());
    }

    @Test
    public void offlineWriteReportsOfflineAndRepublishesProfile() {
        users.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        assertNull(viewModel.saveFullName("New Name"));
        assertEquals(ProfileEvent.OFFLINE, events.get(0));
        assertEquals("Maria Santos", profileState.getData().getFullName());
    }

    @Test
    public void otherWriteFailureReportsGenericError() {
        users.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));
        viewModel.saveMobile("0917 123 4567");
        assertEquals(ProfileEvent.GENERIC_ERROR, events.get(0));
    }

    @Test
    public void addressesAreListedWithOneDefault() {
        addTwoAddresses();
        assertEquals(2, addressState.getData().size());
        assertEquals(1, addressState.getData().stream().filter(Address::isDefault).count());
        assertTrue(addressState.getData().get(0).isDefault());
    }

    @Test
    public void setDefaultMovesTheDefaultAndKeepsExactlyOne() {
        addTwoAddresses();
        Address second = addressState.getData().get(1);
        viewModel.setDefaultAddress(second.getId());
        assertEquals(1, addressState.getData().stream().filter(Address::isDefault).count());
        assertEquals(second.getId(), addressState.getData().get(0).getId());
    }

    @Test
    public void deletingTheDefaultPromotesAnotherAddress() {
        addTwoAddresses();
        Address defaultAddress = addressState.getData().get(0);
        viewModel.deleteAddress(defaultAddress.getId());
        assertEquals(1, addressState.getData().size());
        assertTrue(addressState.getData().get(0).isDefault());
    }

    @Test
    public void deleteFailureOfflineReportsOffline() {
        addTwoAddresses();
        addresses.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        viewModel.deleteAddress(addressState.getData().get(0).getId());
        assertEquals(ProfileEvent.OFFLINE, events.get(0));
        assertEquals(2, addressState.getData().size());
    }

    @Test
    public void setDefaultFailureReportsGenericError() {
        addTwoAddresses();
        addresses.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        viewModel.setDefaultAddress(addressState.getData().get(1).getId());
        assertEquals(ProfileEvent.GENERIC_ERROR, events.get(0));
    }

    @Test
    public void signOutSignsOutAndAsksToRestartRouting() {
        viewModel.signOut();
        assertEquals(1, auth.getSignOutCount());
        assertEquals(ProfileEvent.SIGNED_OUT, events.get(0));
    }

    @Test
    public void deleteAccountReauthenticatesWithAFreshTokenThenDeletes() {
        viewModel.deleteAccount(context);
        assertEquals(1, tokens.getCalls());
        assertEquals("token", auth.getLastReauthToken());
        assertEquals(1, auth.getDeleteCount());
        assertEquals(ProfileEvent.ACCOUNT_DELETED, events.get(0));
        assertEquals(Boolean.FALSE, viewModel.getBusy().getValue());
    }

    @Test
    public void deleteAccountRemovesThePushRegistrationBeforeDeletingOnlyAfterReauthentication() {
        List<String> order = new ArrayList<>();
        ProfileViewModel vm = new ProfileViewModel(auth, users, addresses, tokens, network,
                proceed -> {
                    order.add("push:" + auth.getDeleteCount());
                    proceed.run();
                });
        vm.deleteAccount(context);
        assertEquals(List.of("push:0"), order);
        assertEquals(1, auth.getDeleteCount());

        tokens.setError(AppError.of(AppError.Kind.CANCELLED, "cancelled"));
        ProfileViewModel cancelled = new ProfileViewModel(auth, users, addresses, tokens, network,
                proceed -> {
                    order.add("unexpected");
                    proceed.run();
                });
        cancelled.deleteAccount(context);
        assertEquals(List.of("push:0"), order);
    }

    @Test
    public void cancellingReauthenticationIsSilentAndDeletesNothing() {
        tokens.setError(AppError.of(AppError.Kind.CANCELLED, "cancelled"));
        viewModel.deleteAccount(context);
        assertEquals(0, auth.getDeleteCount());
        assertNull(auth.getLastReauthToken());
        assertTrue(events.isEmpty());
        assertEquals(Boolean.FALSE, viewModel.getBusy().getValue());
    }

    @Test
    public void reauthenticationFailureReportsGenericErrorAndDeletesNothing() {
        tokens.setError(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        viewModel.deleteAccount(context);
        assertEquals(0, auth.getDeleteCount());
        assertEquals(ProfileEvent.GENERIC_ERROR, events.get(0));
    }

    @Test
    public void deleteAccountFailureAfterReauthenticationReportsError() {
        auth.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));
        viewModel.deleteAccount(context);
        assertEquals(ProfileEvent.GENERIC_ERROR, events.get(0));
        assertEquals(Boolean.FALSE, viewModel.getBusy().getValue());
    }

    @Test
    public void deleteAccountOfflineReportsOfflineWithoutAskingForASignIn() {
        network.setOnline(false);
        viewModel.deleteAccount(context);
        assertEquals(0, tokens.getCalls());
        assertEquals(ProfileEvent.OFFLINE, events.get(0));
        assertEquals(Boolean.FALSE, viewModel.getBusy().getValue());
    }

    @Test
    public void offlineProfileAndAddressWritesReportOfflineWithoutWriting() {
        addTwoAddresses();
        network.setOnline(false);

        assertNull(viewModel.saveFullName("New Name"));
        assertNull(viewModel.saveMobile("0918 765 4321"));
        viewModel.deleteAddress(addressState.getData().get(0).getId());
        viewModel.setDefaultAddress(addressState.getData().get(1).getId());

        assertEquals(4, events.size());
        for (ProfileEvent event : events) {
            assertEquals(ProfileEvent.OFFLINE, event);
        }
        assertEquals("Maria Santos", profileState.getData().getFullName());
        assertEquals("+63 917 123 4567", profileState.getData().getMobile().display());
        assertEquals(2, addressState.getData().size());
        assertTrue(addressState.getData().get(0).isDefault());
    }

    @Test
    public void offlineStillReportsInvalidInputInline() {
        network.setOnline(false);
        assertEquals(ProfileFieldError.NAME_EMPTY, viewModel.saveFullName(" "));
        assertEquals(ProfileFieldError.MOBILE_REQUIRED, viewModel.saveMobile(""));
        assertTrue(events.isEmpty());
    }

    @Test
    public void eventsAreConsumedOnce() {
        viewModel.signOut();
        ConsumableEvent<ProfileEvent> event = viewModel.getEvents().getValue();
        assertNotNull(event);
        assertNull(event.consume());
    }

    @Test
    public void mobileTypedWithPlus63SpacingIsSavedAsE164() {
        assertNull(viewModel.saveMobile(" +63 918 765 4321 "));
        assertEquals("+639187654321", profileState.getData().getMobile().e164());
    }
}
