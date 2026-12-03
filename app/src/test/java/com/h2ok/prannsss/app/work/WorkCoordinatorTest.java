package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;

import org.junit.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

public class WorkCoordinatorTest {

    private final FakeAuthRepository auth = new FakeAuthRepository();
    private final CountingScheduler scheduler = new CountingScheduler();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-30T01:00:00Z"));
    private final WorkCoordinator coordinator = new WorkCoordinator(auth, scheduler, clock, new FakeNotificationPrefs());

    @Test
    public void signingInQueuesTheDailyRunAndRunsOnceNow() {
        auth.setSignedIn("u1", "u1@example.com");

        coordinator.onAppScreenStarted();

        assertEquals(1, scheduler.daily);
        assertEquals(1, scheduler.now);
        assertEquals(0, scheduler.cancelled);
    }

    @Test
    public void screensStartingInQuickSuccessionRunOnlyOnce() {
        auth.setSignedIn("u1", "u1@example.com");

        coordinator.onAppScreenStarted();
        clock.advance(Duration.ofMinutes(1));
        coordinator.onAppScreenStarted();
        coordinator.onAppScreenStarted();

        assertEquals(1, scheduler.daily);
        assertEquals(1, scheduler.now);
    }

    @Test
    public void openingTheAppAgainLaterRunsAgain() {
        auth.setSignedIn("u1", "u1@example.com");
        coordinator.onAppScreenStarted();

        clock.advance(WorkCoordinator.APP_OPEN_PAUSE);
        coordinator.onAppScreenStarted();

        assertEquals(1, scheduler.daily);
        assertEquals(2, scheduler.now);
    }

    @Test
    public void signingOutCancelsEverythingOnce() {
        auth.setSignedIn("u1", "u1@example.com");
        coordinator.onAppScreenStarted();
        auth.setSignedIn(null, null);

        coordinator.onAppScreenStarted();
        coordinator.onAppScreenStarted();

        assertEquals(1, scheduler.cancelled);
    }

    @Test
    public void aDifferentUserSigningInGetsTheirOwnDailyRunAndRun() {
        auth.setSignedIn("u1", "u1@example.com");
        coordinator.onAppScreenStarted();
        auth.setSignedIn(null, null);
        coordinator.onAppScreenStarted();
        auth.setSignedIn("u2", "u2@example.com");

        coordinator.onAppScreenStarted();

        assertEquals(2, scheduler.daily);
        assertEquals(2, scheduler.now);
    }

    @Test
    public void startingSignedOutCancelsStaleWorkOnce() {
        coordinator.onAppScreenStarted();
        coordinator.onAppScreenStarted();

        assertEquals(1, scheduler.cancelled);
        assertEquals(0, scheduler.now);
    }

    private static final class CountingScheduler implements JobScheduler {

        int daily;
        int now;
        int cancelled;

        @Override
        public void enqueueDaily() {
            daily++;
        }

        @Override
        public void runNow() {
            now++;
        }

        @Override
        public void planReminders() {
            // Not counted by these tests.
        }

        @Override
        public void cancelReminders() {
            // Not counted by these tests.
        }

        @Override
        public void cancelAll() {
            cancelled++;
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
