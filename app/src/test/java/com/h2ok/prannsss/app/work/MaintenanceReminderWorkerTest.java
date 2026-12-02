package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.ListenableWorker;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.WorkerFactory;
import androidx.work.WorkerParameters;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.TestListenableWorkerBuilder;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.MaintenanceReminderAlerter;
import com.h2ok.prannsss.app.notifications.MaintenanceReminderTexts;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** The maintenance reminder job and worker as WorkManager runs them, and what the scheduler queues. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MaintenanceReminderWorkerTest {

    /** 2026-12-02 09:00 in Manila. */
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final List<AlertMessage> shown = new ArrayList<>();
    private final RecordingScheduler scheduler = new RecordingScheduler();
    private WorkFixture f;
    private FakeMaintenanceRepository maintenance;
    private boolean canPost = true;
    private MaintenanceReminderJob job;

    @Before
    public void setUp() {
        f = new WorkFixture();
        maintenance = new FakeMaintenanceRepository(clock);
        MaintenanceReminderTexts texts = new MaintenanceReminderTexts() {
            @NonNull
            @Override
            public String title(@NonNull List<MaintenanceTask> tasks) {
                return tasks.size() == 1 ? "Maintenance due: " + tasks.get(0).getName()
                        : tasks.size() + " maintenance tasks due";
            }

            @NonNull
            @Override
            public String body(@NonNull List<MaintenanceTask> tasks) {
                StringBuilder lines = new StringBuilder();
                for (MaintenanceTask task : tasks) {
                    lines.append(task.getName()).append('\n');
                }
                return lines.toString().trim();
            }
        };
        MaintenanceReminderAlerter alerter = new MaintenanceReminderAlerter(shown::add, () -> canPost, texts);
        job = new MaintenanceReminderJob(f.auth, f.users, maintenance, f.snapshots, alerter, scheduler, clock, new FakeNotificationPrefs());
    }

    private static MaintenanceTask task(String id, String name, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(id).name(name).intervalDays(30).nextDue(nextDue)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    private MaintenanceReminderWorker worker(int attempt) {
        return TestListenableWorkerBuilder.from(context, MaintenanceReminderWorker.class)
                .setRunAttemptCount(attempt)
                .setWorkerFactory(new WorkerFactory() {
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                            @NonNull String workerClassName, @NonNull WorkerParameters parameters) {
                        return new MaintenanceReminderWorker(appContext, parameters, job);
                    }
                }).build();
    }

    @Test
    public void theOwnersWorkerPostsOneNotificationForTheTaskDueTodayAndQueuesTheNextReminder() {
        maintenance.putTask(task("t1", "Filter change", TODAY));
        maintenance.putTask(task("t2", "Sanitation", TODAY.plusDays(5)));
        f.signInAs(WorkFixture.OWNER_UID);

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertEquals(1, shown.size());
        AlertMessage message = shown.get(0);
        assertEquals("Maintenance due: Filter change", message.getTitle());
        assertEquals(NotificationChannelId.STOCK_MAINTENANCE, message.getChannel());
        assertEquals(AlertTarget.OWNER_MAINTENANCE, message.getTarget());
        assertEquals(1, scheduler.scheduled.size());
        assertEquals(2, scheduler.scheduled.get(0).size());
    }

    @Test
    public void overdueTasksAreAnnouncedTogetherInOneNotification() {
        maintenance.putTask(task("t1", "Filter change", TODAY.minusDays(4)));
        maintenance.putTask(task("t2", "Sanitation", TODAY));
        maintenance.putTask(task("t3", "UV lamp check", TODAY.plusDays(1)));
        f.signInAs(WorkFixture.OWNER_UID);

        worker(0).doWork();

        assertEquals(1, shown.size());
        assertEquals("2 maintenance tasks due", shown.get(0).getTitle());
        assertEquals("Filter change\nSanitation", shown.get(0).getBody());
    }

    @Test
    public void nothingDueStaysQuietButStillQueuesTheNextReminder() {
        maintenance.putTask(task("t1", "Filter change", TODAY.plusDays(3)));
        f.signInAs(WorkFixture.OWNER_UID);

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertTrue(shown.isEmpty());
        assertEquals(1, scheduler.scheduled.size());
    }

    @Test
    public void withoutPermissionNothingIsShownButTheChainContinues() {
        maintenance.putTask(task("t1", "Filter change", TODAY));
        f.signInAs(WorkFixture.OWNER_UID);
        canPost = false;

        worker(0).doWork();

        assertTrue(shown.isEmpty());
        assertEquals(1, scheduler.scheduled.size());
    }

    @Test
    public void aBuyerPhoneNeverReadsNotifiesOrSchedules() {
        maintenance.putTask(task("t1", "Filter change", TODAY));
        f.signInAs(WorkFixture.BUYER_UID);

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertTrue(shown.isEmpty());
        assertTrue(scheduler.scheduled.isEmpty());
        assertEquals(1, scheduler.cancelled);
    }

    @Test
    public void nobodySignedInDoesNothingAndCancelsTheQueuedReminder() {
        maintenance.putTask(task("t1", "Filter change", TODAY));

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertTrue(shown.isEmpty());
        assertTrue(scheduler.scheduled.isEmpty());
        assertEquals(1, scheduler.cancelled);
    }

    @Test
    public void aProfileThatCannotBeReadAsksForARetryUntilTheLastAttempt() {
        maintenance.putTask(task("t1", "Filter change", TODAY));
        f.signInAs(WorkFixture.OWNER_UID);
        f.users.emitError(WorkFixture.OWNER_UID, AppError.of(AppError.Kind.NETWORK, "offline"));

        assertEquals(ListenableWorker.Result.retry(), worker(0).doWork());
        assertEquals(ListenableWorker.Result.retry(), worker(MaintenanceReminderWorker.MAX_ATTEMPTS - 1).doWork());
        assertTrue(scheduler.scheduledAt.isEmpty());

        assertEquals(ListenableWorker.Result.success(), worker(MaintenanceReminderWorker.MAX_ATTEMPTS).doWork());

        assertTrue(shown.isEmpty());
        assertEquals("the chain continues at the next 8 AM in Manila", List.of(Instant.parse("2026-12-03T00:00:00Z")),
                scheduler.scheduledAt);
    }

    // ---- The WorkManager scheduler ----

    private WorkManager initWorkManager() {
        Configuration configuration = new Configuration.Builder()
                .setExecutor(new SynchronousExecutor()).setTaskExecutor(new SynchronousExecutor()).build();
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration);
        return WorkManager.getInstance(context);
    }

    private static long activeCount(List<WorkInfo> infos) {
        return infos.stream().filter(info -> !info.getState().isFinished()).count();
    }

    @Test
    public void theDelayIsTheTimeUntilTheReminderAndNeverNegative() {
        assertEquals(71L * 3_600_000L, WorkManagerMaintenanceReminderScheduler.delayMillis(
                Instant.parse("2026-12-05T00:00:00Z"), NOW));
        assertEquals(0L, WorkManagerMaintenanceReminderScheduler.delayMillis(
                Instant.parse("2026-12-01T00:00:00Z"), NOW));
    }

    @Test
    public void theSchedulerQueuesOneUniqueOneTimeWorkAndANewPlanReplacesIt()
            throws ExecutionException, InterruptedException {
        WorkManager manager = initWorkManager();
        WorkManagerMaintenanceReminderScheduler workScheduler =
                new WorkManagerMaintenanceReminderScheduler(context, clock);

        workScheduler.schedule(List.of(task("t1", "Filter change", TODAY.plusDays(3))));
        List<WorkInfo> first = manager.getWorkInfosForUniqueWork(WorkNames.MAINTENANCE_REMINDER).get();
        assertEquals(1, activeCount(first));
        assertEquals(WorkInfo.State.ENQUEUED, first.get(0).getState());
        assertTrue(first.get(0).getTags().contains(MaintenanceReminderWorker.class.getName()));

        workScheduler.schedule(List.of(task("t1", "Filter change", TODAY.plusDays(1))));

        assertEquals(1, activeCount(manager.getWorkInfosForUniqueWork(WorkNames.MAINTENANCE_REMINDER).get()));
    }

    @Test
    public void planningWithNoTasksCancelsTheQueuedReminder() throws ExecutionException, InterruptedException {
        WorkManager manager = initWorkManager();
        WorkManagerMaintenanceReminderScheduler workScheduler =
                new WorkManagerMaintenanceReminderScheduler(context, clock);
        workScheduler.schedule(List.of(task("t1", "Filter change", TODAY.plusDays(3))));
        assertEquals(1, activeCount(manager.getWorkInfosForUniqueWork(WorkNames.MAINTENANCE_REMINDER).get()));

        workScheduler.schedule(List.of());

        assertFalse(activeCount(manager.getWorkInfosForUniqueWork(WorkNames.MAINTENANCE_REMINDER).get()) > 0);
    }

    @Test
    public void cancelRemovesTheQueuedReminder() throws ExecutionException, InterruptedException {
        WorkManager manager = initWorkManager();
        WorkManagerMaintenanceReminderScheduler workScheduler =
                new WorkManagerMaintenanceReminderScheduler(context, clock);
        workScheduler.scheduleAt(Instant.parse("2026-12-03T00:00:00Z"));

        workScheduler.cancel();

        assertEquals(0, activeCount(manager.getWorkInfosForUniqueWork(WorkNames.MAINTENANCE_REMINDER).get()));
    }

    /** Remembers what was queued. */
    private static final class RecordingScheduler implements MaintenanceReminderScheduler {
        final List<List<MaintenanceTask>> scheduled = new ArrayList<>();
        final List<Instant> scheduledAt = new ArrayList<>();
        int cancelled;

        @Override
        public void schedule(@NonNull List<MaintenanceTask> tasks) {
            scheduled.add(List.copyOf(tasks));
        }

        @Override
        public void scheduleAt(@NonNull Instant at) {
            scheduledAt.add(at);
        }

        @Override
        public void cancel() {
            cancelled++;
        }
    }
}
