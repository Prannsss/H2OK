package com.h2ok.prannsss.app.notifications;

import static com.h2ok.prannsss.app.notifications.LowStockFixtures.item;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.work.LowStockScheduler;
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

/** The owner's low-stock and maintenance watchers follow the switches: cancel when off, queue again when on. */
public class NotificationSwitchesSchedulingTest {

    private static final String OWNER = "owner1";
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeInventoryRepository inventory;
    private FakeMaintenanceRepository maintenance;
    private FakeNotificationPrefs prefs;
    private StockScheduler stockScheduler;
    private MaintenanceScheduler maintenanceScheduler;
    private AlertFixtures.RecordingSink sink;
    private LowStockWatcher lowStockWatcher;
    private MaintenanceReminderWatcher maintenanceWatcher;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        users = new FakeUserRepository();
        users.setProfile(UserProfile.builder().uid(OWNER).role(Role.OWNER).fullName("Owner")
                .email("o@x.com").build());
        inventory = new FakeInventoryRepository();
        maintenance = new FakeMaintenanceRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        prefs = new FakeNotificationPrefs();
        stockScheduler = new StockScheduler();
        maintenanceScheduler = new MaintenanceScheduler();
        sink = new AlertFixtures.RecordingSink();
        LowStockAlerter alerter = new LowStockAlerter(new LowStockFixtures.MemoryPrefs(), sink, () -> true,
                new LowStockFixtures.PlainTexts());
        lowStockWatcher = new LowStockWatcher(auth, users, inventory, alerter, stockScheduler, prefs);
        maintenanceWatcher = new MaintenanceReminderWatcher(auth, users, maintenance, maintenanceScheduler, prefs);
        auth.setSignedIn(OWNER, "o@x.com");
    }

    private static MaintenanceTask task() {
        return new MaintenanceTask.Builder().id("t1").name("Filter change").intervalDays(30)
                .nextDue(LocalDate.of(2026, 12, 2)).createdAt(NOW).updatedAt(NOW).build();
    }

    @Test
    public void lowStockOffAtStartCancelsTheDailyCheckAndWatchesNothing() {
        prefs.setTypeEnabled(NotificationType.LOW_STOCK, false);

        lowStockWatcher.refresh();
        inventory.putItem(item("caps", "Caps", 12, 50));

        assertFalse(lowStockWatcher.isWatching());
        assertEquals(0, stockScheduler.enqueued);
        assertEquals(1, stockScheduler.cancelled);
        assertTrue(sink.posted.isEmpty());
    }

    @Test
    public void switchingLowStockOffCancelsTheCheckAndSwitchingItOnQueuesItAgain() {
        lowStockWatcher.refresh();
        assertTrue(lowStockWatcher.isWatching());
        assertEquals(1, stockScheduler.enqueued);

        prefs.setTypeEnabled(NotificationType.LOW_STOCK, false);
        lowStockWatcher.onPreferencesChanged();

        assertFalse(lowStockWatcher.isWatching());
        assertEquals(1, stockScheduler.cancelled);
        inventory.putItem(item("caps", "Caps", 12, 50));
        assertTrue("no alert while off", sink.posted.isEmpty());

        prefs.setTypeEnabled(NotificationType.LOW_STOCK, true);
        lowStockWatcher.onPreferencesChanged();

        assertTrue(lowStockWatcher.isWatching());
        assertEquals(2, stockScheduler.enqueued);
        assertEquals("the item that is low is announced once it is allowed", 1, sink.posted.size());
    }

    @Test
    public void theMasterSwitchOffAlsoStopsAndCancelsLowStock() {
        lowStockWatcher.refresh();

        prefs.setMasterEnabled(false);
        lowStockWatcher.onPreferencesChanged();

        assertFalse(lowStockWatcher.isWatching());
        assertEquals(1, stockScheduler.cancelled);
    }

    @Test
    public void maintenanceOffCancelsTheReminderAndOnPlansItAgain() {
        maintenance.putTask(task());
        maintenanceWatcher.refresh();
        assertTrue(maintenanceWatcher.isWatching());
        assertEquals(1, maintenanceScheduler.planned.size());

        prefs.setTypeEnabled(NotificationType.MAINTENANCE, false);
        maintenanceWatcher.onPreferencesChanged();

        assertFalse(maintenanceWatcher.isWatching());
        assertEquals(1, maintenanceScheduler.cancelled);

        prefs.setTypeEnabled(NotificationType.MAINTENANCE, true);
        maintenanceWatcher.onPreferencesChanged();

        assertTrue(maintenanceWatcher.isWatching());
        assertEquals("planned again from the current tasks", 2, maintenanceScheduler.planned.size());
    }

    @Test
    public void maintenanceOffAtStartCancelsAReminderQueuedEarlier() {
        prefs.setTypeEnabled(NotificationType.MAINTENANCE, false);

        maintenanceWatcher.refresh();

        assertFalse(maintenanceWatcher.isWatching());
        assertEquals(1, maintenanceScheduler.cancelled);
        assertTrue(maintenanceScheduler.planned.isEmpty());
    }

    @Test
    public void changingAnotherKindLeavesTheOwnerWorkAlone() {
        lowStockWatcher.refresh();
        maintenanceWatcher.refresh();

        prefs.setTypeEnabled(NotificationType.NEW_ORDERS, false);
        lowStockWatcher.onPreferencesChanged();
        maintenanceWatcher.onPreferencesChanged();

        assertTrue(lowStockWatcher.isWatching());
        assertTrue(maintenanceWatcher.isWatching());
        assertEquals(0, stockScheduler.cancelled);
        assertEquals(0, maintenanceScheduler.cancelled);
    }

    private static final class StockScheduler implements LowStockScheduler {
        int enqueued;
        int cancelled;

        @Override
        public void enqueueDaily() {
            enqueued++;
        }

        @Override
        public void cancel() {
            cancelled++;
        }
    }

    private static final class MaintenanceScheduler implements MaintenanceReminderScheduler {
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
