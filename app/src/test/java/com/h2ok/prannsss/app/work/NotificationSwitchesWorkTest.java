package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.schedule.ReminderPlanner;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.LowStockAlerter;
import com.h2ok.prannsss.app.notifications.LowStockPrefs;
import com.h2ok.prannsss.app.notifications.LowStockTexts;
import com.h2ok.prannsss.app.notifications.MaintenanceReminderAlerter;
import com.h2ok.prannsss.app.notifications.MaintenanceReminderTexts;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationType;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;

/**
 * The background work follows the notification switches: reminders, low-stock and maintenance work is
 * cancelled when its switch (or the master) is off and queued again when it is on, while the
 * order-creation work for schedules never stops.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class NotificationSwitchesWorkTest {

    /** Monday 19:00 in Manila: the evening before Tuesday's delivery. */
    private static final Instant TUESDAY_REMINDER = Instant.parse("2026-11-30T11:00:00Z");
    private static final Instant MAINTENANCE_NOW = Instant.parse("2026-12-02T01:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();
    private final FakeNotificationPrefs prefs = new FakeNotificationPrefs();
    private final List<AlertMessage> posted = new ArrayList<>();
    private final CountingQueue queue = new CountingQueue();
    private WorkFixture f;

    @Before
    public void setUp() {
        f = new WorkFixture();
    }

    private ReminderJob reminderJob(Instant now) {
        return new ReminderJob(f.auth, f.users, f.schedules, f.orders, f.catalog, f.station, new ReminderPlanner(),
                f.snapshots, queue, r -> new AlertMessage(NotificationChannelId.REMINDERS,
                        AlertTarget.BUYER_SCHEDULES, null, "Reminder", "body", 1),
                posted::add, () -> true, Clock.fixed(now, ZoneOffset.UTC), prefs);
    }

    @Test
    public void deliveryRemindersOffPlansNothingShowsNothingAndRemovesTheWaitingRun() {
        f.signInAs(WorkFixture.BUYER_UID);
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        prefs.setTypeEnabled(NotificationType.DELIVERY_REMINDERS, false);

        assertEquals(ReminderJob.Outcome.SUCCESS, reminderJob(ScheduleFixtures.NOW).run(null));
        assertEquals(ReminderJob.Outcome.SUCCESS,
                reminderJob(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER));

        assertTrue(queue.scheduled.isEmpty());
        assertEquals(2, queue.cancelCount);
        assertTrue(posted.isEmpty());
    }

    @Test
    public void theMasterSwitchOffStopsTheDeliveryRemindersToo() {
        f.signInAs(WorkFixture.BUYER_UID);
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        prefs.setMasterEnabled(false);

        reminderJob(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);

        assertTrue(queue.scheduled.isEmpty());
        assertTrue(posted.isEmpty());
    }

    @Test
    public void deliveryRemindersBackOnPlanAndShowAgain() {
        f.signInAs(WorkFixture.BUYER_UID);
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        prefs.setTypeEnabled(NotificationType.DELIVERY_REMINDERS, false);
        reminderJob(ScheduleFixtures.NOW).run(null);
        prefs.setTypeEnabled(NotificationType.DELIVERY_REMINDERS, true);

        reminderJob(ScheduleFixtures.NOW).run(null);
        assertEquals(List.of(TUESDAY_REMINDER), queue.scheduled);

        reminderJob(TUESDAY_REMINDER.plusSeconds(30)).run(TUESDAY_REMINDER);
        assertEquals(1, posted.size());
    }

    @Test
    public void otherKindsOffLeaveTheDeliveryRemindersRunning() {
        f.signInAs(WorkFixture.BUYER_UID);
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        prefs.setTypeEnabled(NotificationType.ORDER_UPDATES, false);

        reminderJob(ScheduleFixtures.NOW).run(null);

        assertEquals(List.of(TUESDAY_REMINDER), queue.scheduled);
    }

    @Test
    public void theCoordinatorCancelsOnlyTheReminderWorkWhenDeliveryRemindersGoOff() {
        CountingScheduler scheduler = new CountingScheduler();
        WorkCoordinator coordinator = new WorkCoordinator(f.auth, scheduler, f.clock, prefs);
        f.signInAs(WorkFixture.BUYER_UID);
        coordinator.onAppScreenStarted();
        int dailyBefore = scheduler.daily;
        int nowBefore = scheduler.now;

        prefs.setTypeEnabled(NotificationType.DELIVERY_REMINDERS, false);
        coordinator.onNotificationPrefsChanged();

        assertEquals(1, scheduler.reminderCancels);
        assertEquals(0, scheduler.reminderPlans);
        assertEquals("order-creation work is untouched", dailyBefore, scheduler.daily);
        assertEquals(nowBefore, scheduler.now);
        assertEquals(0, scheduler.cancelAll);
    }

    @Test
    public void theCoordinatorPlansTheRemindersAgainWhenTheyComeBackOn() {
        CountingScheduler scheduler = new CountingScheduler();
        WorkCoordinator coordinator = new WorkCoordinator(f.auth, scheduler, f.clock, prefs);
        f.signInAs(WorkFixture.BUYER_UID);
        prefs.setMasterEnabled(false);
        coordinator.onNotificationPrefsChanged();

        prefs.setMasterEnabled(true);
        coordinator.onNotificationPrefsChanged();

        assertEquals(1, scheduler.reminderCancels);
        assertEquals(1, scheduler.reminderPlans);
    }

    @Test
    public void theCoordinatorDoesNothingWhenNobodyIsSignedIn() {
        CountingScheduler scheduler = new CountingScheduler();
        WorkCoordinator coordinator = new WorkCoordinator(f.auth, scheduler, f.clock, prefs);

        prefs.setMasterEnabled(false);
        coordinator.onNotificationPrefsChanged();

        assertEquals(0, scheduler.reminderCancels);
        assertEquals(0, scheduler.reminderPlans);
    }

    @Test
    public void scheduledOrdersAreStillCreatedWithEveryNotificationOff() {
        prefs.setMasterEnabled(false);
        for (NotificationType type : NotificationType.values()) {
            prefs.setTypeEnabled(type, false);
        }
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        f.signInAs(WorkFixture.OWNER_UID);

        f.job().run();

        assertNotNull("the order for tomorrow is made", f.orders.getOrder("sched_s1_20261201"));
    }

    @Test
    public void cancellingTheRemindersLeavesTheOrderCreationWorkQueued()
            throws ExecutionException, InterruptedException {
        Configuration configuration = new Configuration.Builder().setExecutor(new SynchronousExecutor())
                .setTaskExecutor(new SynchronousExecutor()).build();
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration);
        WorkManager manager = WorkManager.getInstance(context);
        WorkManagerJobScheduler scheduler = new WorkManagerJobScheduler(context);
        scheduler.enqueueDaily();
        scheduler.runNow();
        new WorkManagerReminderQueue(context).scheduleFire(Instant.parse("2030-01-01T00:00:00Z"),
                Instant.parse("2029-12-31T00:00:00Z"));
        assertFalse(unfinished(manager, WorkNames.REMINDER_FIRE).isEmpty());

        scheduler.cancelReminders();

        assertTrue(unfinished(manager, WorkNames.REMINDER_FIRE).isEmpty());
        assertTrue(unfinished(manager, WorkNames.REMINDER_PLAN).isEmpty());
        assertFalse("the daily order run keeps going", unfinished(manager, WorkNames.DAILY_ORDERS).isEmpty());
        assertFalse("the run-now order run keeps going", unfinished(manager, WorkNames.ORDERS_NOW).isEmpty());
    }

    private static List<WorkInfo> unfinished(WorkManager manager, String name)
            throws ExecutionException, InterruptedException {
        List<WorkInfo> open = new ArrayList<>();
        for (WorkInfo info : manager.getWorkInfosForUniqueWork(name).get()) {
            if (!info.getState().isFinished()) {
                open.add(info);
            }
        }
        return open;
    }

    @Test
    public void lowStockJobDoesNothingWhileItsSwitchIsOff() {
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        inventory.putItem(InventoryItem.of("caps", "caps", QuantityUnit.PIECES, Quantity.ofUnits(12),
                Quantity.ofUnits(50), null));
        Set<String> remembered = new HashSet<>();
        LowStockPrefs memory = new LowStockPrefs() {
            @NonNull
            @Override
            public Set<String> getLowIds() {
                return Set.copyOf(remembered);
            }

            @Override
            public void setLowIds(@NonNull Set<String> lowIds) {
                remembered.clear();
                remembered.addAll(lowIds);
            }
        };
        LowStockAlerter alerter = new LowStockAlerter(memory, posted::add, () -> true, new LowStockTexts() {
            @NonNull
            @Override
            public String title(@NonNull List<InventoryItem> items) {
                return "Low";
            }

            @NonNull
            @Override
            public String body(@NonNull List<InventoryItem> items) {
                return "body";
            }
        });
        LowStockJob job = new LowStockJob(f.auth, f.users, inventory, f.snapshots, alerter, prefs);
        f.signInAs(WorkFixture.OWNER_UID);
        prefs.setTypeEnabled(NotificationType.LOW_STOCK, false);

        assertEquals(LowStockJob.Outcome.SUCCESS, job.run());
        assertTrue(posted.isEmpty());
        assertTrue("nothing is remembered, so it is announced once switched on", remembered.isEmpty());

        prefs.setTypeEnabled(NotificationType.LOW_STOCK, true);
        job.run();

        assertEquals(1, posted.size());
    }

    @Test
    public void maintenanceJobPostsAndQueuesNothingWhileItsSwitchIsOff() {
        Clock clock = Clock.fixed(MAINTENANCE_NOW, ZoneOffset.UTC);
        FakeMaintenanceRepository maintenance = new FakeMaintenanceRepository(clock);
        maintenance.putTask(new MaintenanceTask.Builder().id("t1").name("Filter change").intervalDays(30)
                .nextDue(LocalDate.of(2026, 12, 2)).createdAt(MAINTENANCE_NOW).updatedAt(MAINTENANCE_NOW).build());
        List<Integer> planned = new ArrayList<>();
        int[] cancelled = {0};
        MaintenanceReminderScheduler scheduler = new MaintenanceReminderScheduler() {
            @Override
            public void schedule(@NonNull List<MaintenanceTask> tasks) {
                planned.add(tasks.size());
            }

            @Override
            public void scheduleAt(@NonNull Instant at) {
                planned.add(-1);
            }

            @Override
            public void cancel() {
                cancelled[0]++;
            }
        };
        MaintenanceReminderAlerter alerter = new MaintenanceReminderAlerter(posted::add, () -> true,
                new MaintenanceReminderTexts() {
                    @NonNull
                    @Override
                    public String title(@NonNull List<MaintenanceTask> tasks) {
                        return "Due";
                    }

                    @NonNull
                    @Override
                    public String body(@NonNull List<MaintenanceTask> tasks) {
                        return "body";
                    }
                });
        MaintenanceReminderJob job = new MaintenanceReminderJob(f.auth, f.users, maintenance, f.snapshots,
                alerter, scheduler, clock, prefs);
        f.signInAs(WorkFixture.OWNER_UID);
        prefs.setTypeEnabled(NotificationType.MAINTENANCE, false);

        assertEquals(MaintenanceReminderJob.Outcome.SUCCESS, job.run());

        assertTrue(posted.isEmpty());
        assertTrue(planned.isEmpty());
        assertEquals(1, cancelled[0]);

        prefs.setTypeEnabled(NotificationType.MAINTENANCE, true);
        job.run();

        assertEquals(1, posted.size());
        assertEquals(List.of(1), planned);
    }

    private static final class CountingQueue implements ReminderQueue {
        final List<Instant> scheduled = new ArrayList<>();
        int cancelCount;

        @Override
        public void scheduleFire(@NonNull Instant fireAt, @NonNull Instant now) {
            scheduled.add(fireAt);
        }

        @Override
        public void cancelFire() {
            cancelCount++;
        }
    }

    private static final class CountingScheduler implements JobScheduler {
        int daily;
        int now;
        int reminderPlans;
        int reminderCancels;
        int cancelAll;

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
            reminderPlans++;
        }

        @Override
        public void cancelReminders() {
            reminderCancels++;
        }

        @Override
        public void cancelAll() {
            cancelAll++;
        }
    }
}
