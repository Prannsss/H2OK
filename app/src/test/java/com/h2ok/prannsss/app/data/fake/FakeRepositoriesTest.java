package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import org.junit.Rule;
import org.junit.Test;

public class FakeRepositoriesTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static UserProfile buyer() {
        return UserProfile.builder().uid("u").role(Role.BUYER).fullName("Maria")
                .email("m@x.com").build();
    }

    @Test
    public void authSignInSetsCurrentUser() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setProfileToReturn(buyer());
        auth.signInWithGoogleIdToken("tok", r -> assertTrue(r.isSuccess()));
        assertEquals("u", auth.currentUid());
        auth.signOut();
        assertNull(auth.currentUid());
    }

    @Test
    public void authFailureIsConfigurable() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setFailure(AppError.of(AppError.Kind.CANCELLED, "x"));
        auth.signInWithGoogleIdToken("tok", r ->
                assertEquals(AppError.Kind.CANCELLED, r.getError().getKind()));
    }

    @Test
    public void userOnboardingUpdatesProfile() {
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(buyer());
        Address a = Address.builder().line("L").barangay("B").city("C").build();
        users.completeOnboarding("u", "Maria C", PhoneNumber.parse("09171234567"), a, r -> { });
        UserProfile p = users.observeProfile("u").getValue().getValue();
        assertTrue(p.isOnboardingComplete());
        assertEquals("Maria C", p.getFullName());
        assertTrue(users.getLastOnboardingAddress().isDefault());
    }

    @Test
    public void userFailureLeavesProfileUntouched() {
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(buyer());
        users.setFailure(AppError.of(AppError.Kind.NETWORK, "off"));
        users.updateFullName("u", "New", r -> assertFalse(r.isSuccess()));
        assertEquals("Maria", users.observeProfile("u").getValue().getValue().getFullName());
    }

    @Test
    public void stationEnsureDefaultsOnlyWhenMissing() {
        FakeStationRepository station = new FakeStationRepository();
        station.ensureDefaults(r -> { });
        assertEquals(StationSettings.defaults(), station.observeSettings().getValue().getValue());
        StationSettings custom = StationSettings.defaults().toBuilder().name("Other").build();
        station.setSettings(custom);
        station.ensureDefaults(r -> { });
        assertEquals("Other", station.observeSettings().getValue().getValue().getName());
    }
}
