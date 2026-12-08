package com.h2ok.prannsss.app.live;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * When the owner's live service starts and stops: opening hours in Asia/Manila, the switch, "Stop for
 * today", sign-out, a buyer account, and a start the system refuses. 2026-12-08 is a Tuesday.
 */
public class StationLiveControllerTest {

    private static final String OWNER_UID = "owner";
    // 10:00 in Manila on Tuesday 2026-12-08 (UTC+8).
    private static final Instant TUESDAY_10_MANILA = Instant.parse("2026-12-08T02:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeStationRepository station;
    private FakeStationLivePrefs prefs;
    private FakeLiveServiceLauncher launcher;

    @Before
    public void setUp() {
        // Built here, after the rule: LiveData cannot be set before it runs.
        auth = new FakeAuthRepository();
        users = new FakeUserRepository();
        station = new FakeStationRepository();
        prefs = new FakeStationLivePrefs();
        launcher = new FakeLiveServiceLauncher();
    }

    private StationLiveController controllerAt(Instant now) {
        return new StationLiveController(auth, users, station, prefs, launcher,
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private void signInAs(Role role) {
        auth.setSignedIn(OWNER_UID, "o@x.com");
        users.setProfile(UserProfile.builder().uid(OWNER_UID).role(role).fullName("Pat").email("o@x.com").build());
        station.setSettings(StationSettings.defaults());
    }

    @Test
    public void theOwnerOpeningTheAppDuringHoursStartsTheService() {
        signInAs(Role.OWNER);

        controllerAt(TUESDAY_10_MANILA).refresh();

        assertTrue(launcher.isRunning());
    }

    @Test
    public void theClockIsReadInManilaNotInUtc() {
        signInAs(Role.OWNER);
        // 23:00 UTC on Monday is 07:00 Tuesday in Manila: before opening.
        controllerAt(Instant.parse("2026-12-07T23:00:00Z")).refresh();
        assertFalse(launcher.isRunning());

        // 00:30 UTC on Tuesday is 08:30 in Manila: open.
        controllerAt(Instant.parse("2026-12-08T00:30:00Z")).refresh();
        assertTrue(launcher.isRunning());
    }

    @Test
    public void afterClosingTimeItDoesNotStart() {
        signInAs(Role.OWNER);

        // 18:00 Manila.
        controllerAt(Instant.parse("2026-12-08T10:00:00Z")).refresh();

        assertFalse(launcher.isRunning());
    }

    @Test
    public void aBuyerNeverGetsTheService() {
        signInAs(Role.BUYER);

        controllerAt(TUESDAY_10_MANILA).refresh();

        assertFalse(launcher.isRunning());
        assertEquals(0, launcher.getStartCalls());
    }

    @Test
    public void nothingStartsUntilTheRoleAndTheHoursAreKnown() {
        auth.setSignedIn(OWNER_UID, "o@x.com");

        controllerAt(TUESDAY_10_MANILA).refresh();

        assertEquals(0, launcher.getStartCalls());
    }

    @Test
    public void startsWhenTheSettingsArriveAfterTheScreenStarted() {
        auth.setSignedIn(OWNER_UID, "o@x.com");
        users.setProfile(UserProfile.builder().uid(OWNER_UID).role(Role.OWNER).fullName("Pat").email("o@x.com").build());
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();
        assertFalse(launcher.isRunning());

        station.setSettings(StationSettings.defaults());

        assertTrue(launcher.isRunning());
    }

    @Test
    public void signingOutStopsTheService() {
        signInAs(Role.OWNER);
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();
        assertTrue(launcher.isRunning());

        auth.signOut();
        controller.refresh();

        assertFalse(launcher.isRunning());
    }

    @Test
    public void aDifferentSignedInUserWhoIsNotTheOwnerStopsIt() {
        signInAs(Role.OWNER);
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();
        assertTrue(launcher.isRunning());

        auth.setSignedIn("buyer", "b@x.com");
        users.setProfile(UserProfile.builder().uid("buyer").role(Role.BUYER).fullName("Ana").email("b@x.com").build());
        controller.refresh();

        assertFalse(launcher.isRunning());
    }

    @Test
    public void stopForTodayStopsItAndRemembersTodayInManila() {
        signInAs(Role.OWNER);
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();

        controller.stopForToday();

        assertFalse(launcher.isRunning());
        assertEquals(LocalDate.of(2026, 12, 8), prefs.getStoppedFor());
    }

    @Test
    public void afterStopForTodayOpeningTheAppAgainDoesNotRestartIt() {
        signInAs(Role.OWNER);
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();
        controller.stopForToday();
        int starts = launcher.getStartCalls();

        controller.refresh();

        assertFalse(launcher.isRunning());
        assertEquals(starts, launcher.getStartCalls());
    }

    @Test
    public void theNextDayItStartsAgain() {
        signInAs(Role.OWNER);
        controllerAt(TUESDAY_10_MANILA).stopForToday();

        controllerAt(Instant.parse("2026-12-09T02:00:00Z")).refresh();

        assertTrue(launcher.isRunning());
    }

    @Test
    public void switchingItOffStopsItAndKeepsItOff() {
        signInAs(Role.OWNER);
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();

        controller.setEnabled(false);
        controller.refresh();

        assertFalse(launcher.isRunning());
        assertFalse(prefs.isEnabled());
    }

    @Test
    public void switchingItBackOnDuringHoursStartsItAgain() {
        signInAs(Role.OWNER);
        StationLiveController controller = controllerAt(TUESDAY_10_MANILA);
        controller.refresh();
        controller.setEnabled(false);

        controller.setEnabled(true);

        assertTrue(launcher.isRunning());
    }

    @Test
    public void aRefusedStartIsNotAnError() {
        signInAs(Role.OWNER);
        launcher.setRefuseStarts(true);

        controllerAt(TUESDAY_10_MANILA).refresh();

        // It tried (the next screen start tries again) and nothing crashed.
        assertFalse(launcher.isRunning());
        assertTrue(launcher.getStartCalls() >= 1);
    }
}
