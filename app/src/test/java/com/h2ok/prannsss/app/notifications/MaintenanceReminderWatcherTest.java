package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.work.MaintenanceReminderScheduler;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class MaintenanceReminderWatcherTest {

    private static final String OWNER = "owner1";
    private static final String BUYER = "buyer1";
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeMaintenanceRepository maintenance;
    private RecordingScheduler scheduler;
    private MaintenanceReminderWatcher watcher;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(profile(OWNER, Role.OWNER));
        users.setProfile(profile(BUYER, Role.BUYER));
        maintenance = new FakeMaintenanceRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        scheduler = new RecordingScheduler();
        watcher = new MaintenanceReminderWatcher(auth, users, maintenance, scheduler, new FakeNotificationPrefs());
    }

    private static UserProfile profile(String uid, Role role) {
        return UserProfile.builder().uid(uid).role(role).fullName("Test User").email(uid + "@x.com").build();
    }

    private static MaintenanceTask task(String id, String name, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(id).name(name).intervalDays(30).nextDue(nextDue)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    @Test
    public void theOwnersReminderIsPlannedFromTheTasksWhenWatchingStarts() {
        maintenance.putTask(task("t1", "Filter change", TODAY.plusDays(3)));
        auth.setSignedIn(OWNER, "o@x.com");

        watcher.refresh();

        assertTrue(watcher.isWatching());
        assertEquals(1, scheduler.planned.size());
        assertEquals(1, scheduler.planned.get(0).size());
    }

    @Test
    public void everyTaskChangeReschedulesTheReminder() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        int atStart = scheduler.planned.size();

        maintenance.putTask(task("t1", "Filter change", TODAY.plusDays(3)));
        maintenance.markDone(task("t1", "Filter change", TODAY.plusDays(3)), TODAY, result -> { });
        maintenance.delete("t1", result -> { });

        assertEquals(atStart + 3, scheduler.planned.size());
        assertEquals("the last plan has no task left", 0, scheduler.planned.get(scheduler.planned.size() - 1).size());
    }

    @Test
    public void markingATaskDoneMovesTheDateTheReminderIsPlannedFor() {
        maintenance.putTask(task("t1", "Filter change", TODAY.minusDays(2)));
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();

        maintenance.markDone(task("t1", "Filter change", TODAY.minusDays(2)), TODAY, result -> { });

        List<MaintenanceTask> last = scheduler.planned.get(scheduler.planned.size() - 1);
        assertEquals(TODAY.plusDays(30), last.get(0).getNextDue());
    }

    @Test
    public void watchingStartsOnceNoMatterHowOftenItIsRefreshed() {
        auth.setSignedIn(OWNER, "o@x.com");

        watcher.refresh();
        watcher.refresh();
        int afterRefresh = scheduler.planned.size();
        maintenance.putTask(task("t1", "Filter change", TODAY));

        assertEquals(afterRefresh + 1, scheduler.planned.size());
        assertEquals(0, scheduler.cancelled);
    }

    @Test
    public void aBuyerIsNeverScheduled() {
        maintenance.putTask(task("t1", "Filter change", TODAY));
        auth.setSignedIn(BUYER, "b@x.com");

        watcher.refresh();
        maintenance.putTask(task("t2", "Sanitation", TODAY));

        assertFalse(watcher.isWatching());
        assertTrue(scheduler.planned.isEmpty());
    }

    @Test
    public void signingOutStopsWatchingAndCancelsTheReminderOnce() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        auth.setSignedIn(null, null);
        int planned = scheduler.planned.size();

        watcher.refresh();
        watcher.refresh();
        maintenance.putTask(task("t1", "Filter change", TODAY));

        assertFalse(watcher.isWatching());
        assertEquals(planned, scheduler.planned.size());
        assertEquals(1, scheduler.cancelled);
    }

    @Test
    public void aBuyerSigningInAfterTheOwnerStopsTheReminderOnThatPhone() {
        auth.setSignedIn(OWNER, "o@x.com");
        watcher.refresh();
        auth.setSignedIn(BUYER, "b@x.com");

        watcher.refresh();

        assertFalse(watcher.isWatching());
        assertTrue(scheduler.cancelled >= 1);
    }

    private static final class RecordingScheduler implements MaintenanceReminderScheduler {
        final List<List<MaintenanceTask>> planned = new ArrayList<>();
        int cancelled;

        @Override
        public void schedule(@NonNull List<MaintenanceTask> tasks) {
            planned.add(List.copyOf(tasks));
        }

        @Override
        public void scheduleAt(@NonNull Instant at) {
            // Not used by the watcher.
        }

        @Override
        public void cancel() {
            cancelled++;
        }
    }
}
