package com.h2ok.prannsss.app.notifications;

import static org.junit.Assert.assertEquals;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.work.JobScheduler;
import com.h2ok.prannsss.app.work.LowStockScheduler;
import com.h2ok.prannsss.app.work.MaintenanceReminderScheduler;
import com.h2ok.prannsss.app.work.WorkCoordinator;

import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/** Turning a switch while the app runs reaches the schedulers, once per change. */
public class NotificationPrefsSyncTest {

    private static final String OWNER = "owner1";
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private int stockCancels;
    private int maintenanceCancels;
    private int reminderCancels;
    private int reminderPlans;

    @Test
    public void aChangeReachesEveryScheduler() {
        FakeNotificationPrefs prefs = new FakeNotificationPrefs();
        FakeAuthRepository auth = new FakeAuthRepository();
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(UserProfile.builder().uid(OWNER).role(Role.OWNER).fullName("Owner")
                .email("o@x.com").build());
        auth.setSignedIn(OWNER, "o@x.com");
        LowStockWatcher stock = new LowStockWatcher(auth, users, new FakeInventoryRepository(),
                new LowStockAlerter(new LowStockFixtures.MemoryPrefs(), m -> { }, () -> true,
                        new LowStockFixtures.PlainTexts()),
                new LowStockScheduler() {
                    @Override
                    public void enqueueDaily() {
                        // Counted by the cancel only.
                    }

                    @Override
                    public void cancel() {
                        stockCancels++;
                    }
                }, prefs);
        MaintenanceReminderWatcher maintenance = new MaintenanceReminderWatcher(auth, users,
                new FakeMaintenanceRepository(Clock.fixed(NOW, ZoneOffset.UTC)), new MaintenanceReminderScheduler() {
                    @Override
                    public void schedule(@NonNull List<MaintenanceTask> tasks) {
                        // Not counted.
                    }

                    @Override
                    public void scheduleAt(@NonNull Instant at) {
                        // Not counted.
                    }

                    @Override
                    public void cancel() {
                        maintenanceCancels++;
                    }
                }, prefs);
        WorkCoordinator work = new WorkCoordinator(auth, new JobScheduler() {
            @Override
            public void enqueueDaily() {
                // Not counted.
            }

            @Override
            public void runNow() {
                // Not counted.
            }

            @Override
            public void planReminders() {
                reminderPlans++;
            }

            @Override
            public void cancelReminders() {
                reminderCancels++;
            }

            @Override
            public void cancelAll() {
                // Not counted.
            }
        }, Clock.fixed(NOW, ZoneOffset.UTC), prefs);
        stock.refresh();
        maintenance.refresh();
        NotificationPrefsSync sync = new NotificationPrefsSync(prefs, stock, maintenance, work);

        sync.start();
        sync.start();
        assertEquals("starting changes nothing", 0, stockCancels + maintenanceCancels + reminderCancels
                + reminderPlans);

        prefs.setMasterEnabled(false);

        assertEquals(1, stockCancels);
        assertEquals(1, maintenanceCancels);
        assertEquals(1, reminderCancels);

        prefs.setMasterEnabled(true);

        assertEquals(1, reminderPlans);
    }
}
