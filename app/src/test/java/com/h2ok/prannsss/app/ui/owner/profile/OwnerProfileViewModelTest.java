package com.h2ok.prannsss.app.ui.owner.profile;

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

public class OwnerProfileViewModelTest {

    private static final String UID = "owner1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeNetworkStatus network;
    private OwnerProfileViewModel viewModel;
    private final List<OwnerProfileEvent> events = new ArrayList<>();
    private UiState<UserProfile> state;

    private static UserProfile owner(PhoneNumber mobile) {
        return UserProfile.builder().uid(UID).role(Role.OWNER).fullName("Ana Reyes")
                .email("ana@example.com").mobile(mobile).onboardingComplete(true).build();
    }

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "ana@example.com");
        users = new FakeUserRepository();
        users.setProfile(owner(null));
        network = new FakeNetworkStatus();
        viewModel = new OwnerProfileViewModel(auth, users, network);
        Observer<UiState<UserProfile>> stateObserver = s -> state = s;
        viewModel.getProfile().observeForever(stateObserver);
        Observer<ConsumableEvent<OwnerProfileEvent>> eventObserver = e -> {
            OwnerProfileEvent content = e.consume();
            if (content != null) {
                events.add(content);
            }
        };
        viewModel.getEvents().observeForever(eventObserver);
    }

    private UserProfile stored() {
        return users.observeProfile(UID).getValue().getValue();
    }

    @Test
    public void loadsTheOwnerProfile() {
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals("Ana Reyes", state.getData().getFullName());
        assertEquals("A", state.getData().initial());
    }

    @Test
    public void loadingStateBeforeTheProfileArrives() {
        FakeUserRepository empty = new FakeUserRepository();
        OwnerProfileViewModel fresh = new OwnerProfileViewModel(auth, empty, network);
        fresh.getProfile().observeForever(s -> state = s);
        assertTrue(state.isLoading());
        assertNull(state.getData());
    }

    @Test
    public void errorWhenProfileCannotBeReadAtAll() {
        FakeUserRepository broken = new FakeUserRepository();
        broken.emitError(UID, AppError.of(AppError.Kind.UNKNOWN, "boom"));
        OwnerProfileViewModel fresh = new OwnerProfileViewModel(auth, broken, network);
        fresh.getProfile().observeForever(s -> state = s);
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertNotNull(state.getError());
        assertNull(state.getData());
    }

    @Test
    public void errorKeepsLastProfileOnScreen() {
        users.emitError(UID, AppError.of(AppError.Kind.NETWORK, "offline"));
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals("Ana Reyes", state.getData().getFullName());
    }

    @Test
    public void retryListensAgainAndRecovers() {
        users.emitError(UID, AppError.of(AppError.Kind.UNKNOWN, "boom"));
        users.setProfile(owner(null));
        viewModel.retry();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
    }

    @Test
    public void notSignedInShowsAnError() {
        FakeAuthRepository signedOut = new FakeAuthRepository();
        OwnerProfileViewModel vm = new OwnerProfileViewModel(signedOut, users, network);
        vm.getProfile().observeForever(s -> state = s);
        assertEquals(AppError.Kind.NOT_SIGNED_IN, state.getError().getKind());
    }

    @Test
    public void validNameIsSavedAndTrimmed() {
        assertNull(viewModel.saveFullName("  Ana Maria Reyes "));
        assertEquals("Ana Maria Reyes", stored().getFullName());
        assertEquals(List.of(OwnerProfileEvent.SAVED), events);
    }

    @Test
    public void blankNameIsRejected() {
        assertEquals(OwnerProfileFieldError.NAME_EMPTY, viewModel.saveFullName("   "));
        assertEquals("Ana Reyes", stored().getFullName());
        assertTrue(events.isEmpty());
    }

    @Test
    public void tooLongNameIsRejected() {
        String longName = "A".repeat(ProfileRules.MAX_NAME_LENGTH + 1);
        assertEquals(OwnerProfileFieldError.NAME_TOO_LONG, viewModel.saveFullName(longName));
        assertEquals("Ana Reyes", stored().getFullName());
    }

    @Test
    public void validMobileIsSaved() {
        assertNull(viewModel.saveMobile("0917 123 4567"));
        assertEquals(PhoneNumber.parse("0917 123 4567"), stored().getMobile());
        assertEquals(List.of(OwnerProfileEvent.SAVED), events);
    }

    @Test
    public void invalidMobileIsRejected() {
        assertEquals(OwnerProfileFieldError.MOBILE_INVALID, viewModel.saveMobile("12345"));
        assertNull(stored().getMobile());
        assertTrue(events.isEmpty());
    }

    @Test
    public void blankMobileWhenNoneSavedChangesNothing() {
        assertNull(viewModel.saveMobile("  "));
        assertNull(stored().getMobile());
        assertTrue(events.isEmpty());
    }

    @Test
    public void blankMobileRemovesASavedNumber() {
        users.setProfile(owner(PhoneNumber.parse("0917 123 4567")));
        assertNull(viewModel.saveMobile(""));
        assertNull(stored().getMobile());
        assertEquals(List.of(OwnerProfileEvent.SAVED), events);
    }

    @Test
    public void offlineBlocksSavingAndKeepsTheText() {
        network.setOnline(false);
        assertEquals(OwnerProfileFieldError.OFFLINE, viewModel.saveFullName("New Name"));
        assertEquals(OwnerProfileFieldError.OFFLINE, viewModel.saveMobile("0917 123 4567"));
        assertEquals("Ana Reyes", stored().getFullName());
        assertNull(stored().getMobile());
        assertTrue(events.isEmpty());
    }

    @Test
    public void offlineStillReportsInvalidInputFirst() {
        network.setOnline(false);
        assertEquals(OwnerProfileFieldError.NAME_EMPTY, viewModel.saveFullName(""));
    }

    @Test
    public void failedWriteReportsAnErrorAndRestoresTheProfile() {
        users.setFailure(AppError.of(AppError.Kind.UNKNOWN, "denied"));
        assertNull(viewModel.saveFullName("New Name"));
        assertEquals(List.of(OwnerProfileEvent.GENERIC_ERROR), events);
        assertEquals("Ana Reyes", state.getData().getFullName());
    }

    @Test
    public void networkFailureOfAWriteReportsOffline() {
        users.setFailure(AppError.of(AppError.Kind.NETWORK, "lost connection"));
        assertNull(viewModel.saveMobile("0917 123 4567"));
        assertEquals(List.of(OwnerProfileEvent.OFFLINE), events);
    }

    @Test
    public void nameWithExtraSpacesIsSavedInTitleCase() {
        assertNull(viewModel.saveFullName("  maria   dela  cruz "));

        assertEquals("Maria Dela Cruz", stored().getFullName());
    }

    @Test
    public void nameThatIsOnlySpacesIsRejected() {
        assertEquals(OwnerProfileFieldError.NAME_EMPTY, viewModel.saveFullName("   \n  "));
        assertEquals("Ana Reyes", stored().getFullName());
    }

    @Test
    public void spacedAndZeroPrefixedMobilesAreSavedAsE164() {
        assertNull(viewModel.saveMobile("0917 123  4567"));
        assertEquals("+639171234567", stored().getMobile().e164());

        assertNull(viewModel.saveMobile("+63 918 765 4321"));
        assertEquals("+639187654321", stored().getMobile().e164());

        assertNull(viewModel.saveMobile("9191112222"));
        assertEquals("+639191112222", stored().getMobile().e164());
    }

    @Test
    public void incompleteMobileIsRejectedWithTheSharedError() {
        assertEquals(OwnerProfileFieldError.MOBILE_INVALID, viewModel.saveMobile("+63 917 123"));
    }
}
