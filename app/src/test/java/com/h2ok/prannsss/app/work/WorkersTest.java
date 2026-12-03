package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.ListenableWorker;
import androidx.work.WorkerFactory;
import androidx.work.WorkerParameters;
import androidx.work.testing.TestListenableWorkerBuilder;

import com.h2ok.prannsss.app.domain.schedule.ReminderPlanner;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** The workers as WorkManager runs them: the right result for the job's outcome. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class WorkersTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();
    private WorkFixture f;

    @Before
    public void setUp() {
        f = new WorkFixture();
    }

    private ScheduleOrderWorker orderWorker(int attempt) {
        return TestListenableWorkerBuilder.from(context, ScheduleOrderWorker.class)
                .setRunAttemptCount(attempt)
                .setWorkerFactory(new WorkerFactory() {
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                            @NonNull String workerClassName, @NonNull WorkerParameters parameters) {
                        return new ScheduleOrderWorker(appContext, parameters, f.job());
                    }
                }).build();
    }

    @Test
    public void theOrderWorkerCreatesDueOrdersAndSucceeds() {
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        f.signInAs(WorkFixture.OWNER_UID);

        ListenableWorker.Result result = orderWorker(0).doWork();

        assertEquals(ListenableWorker.Result.success(), result);
        assertNotNull(f.orders.getOrder("sched_s1_20261201"));
    }

    @Test
    public void theOrderWorkerAsksForARetryWhenOffline() {
        f.signInAs(WorkFixture.OWNER_UID);
        f.network.setOnline(false);

        assertEquals(ListenableWorker.Result.retry(), orderWorker(0).doWork());
    }

    @Test
    public void theOrderWorkerGivesUpAfterTheLastAttempt() {
        f.signInAs(WorkFixture.OWNER_UID);
        f.network.setOnline(false);

        assertEquals(ListenableWorker.Result.success(), orderWorker(ScheduleOrderWorker.MAX_ATTEMPTS).doWork());
    }

    @Test
    public void theReminderWorkerPlansWithoutInputAndFiresWithIt() {
        f.schedules.seed(ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY));
        f.signInAs(WorkFixture.BUYER_UID);
        List<Instant> queued = new ArrayList<>();
        List<AlertMessage> shown = new ArrayList<>();
        Instant fireAt = Instant.parse("2026-11-30T11:00:00Z");

        ReminderWorker plan = reminderWorker(queued, shown, ScheduleFixtures.NOW, null);
        assertEquals(ListenableWorker.Result.success(), plan.doWork());
        assertEquals(List.of(fireAt), queued);
        assertTrue(shown.isEmpty());

        queued.clear();
        ReminderWorker fire = reminderWorker(queued, shown, fireAt.plusSeconds(20), fireAt);
        assertEquals(ListenableWorker.Result.success(), fire.doWork());
        assertEquals(1, shown.size());
        assertEquals(List.of(Instant.parse("2026-12-07T11:00:00Z")), queued);
    }

    private ReminderWorker reminderWorker(List<Instant> queued, List<AlertMessage> shown, Instant now,
            Instant fireAt) {
        ReminderQueue queue = new ReminderQueue() {
            @Override
            public void scheduleFire(@NonNull Instant at, @NonNull Instant current) {
                queued.add(at);
            }

            @Override
            public void cancelFire() {
                queued.clear();
            }
        };
        ReminderJob job = new ReminderJob(f.auth, f.users, f.schedules, f.orders, f.catalog, f.station,
                new ReminderPlanner(), f.snapshots, queue, r -> new AlertMessage(
                        com.h2ok.prannsss.app.notifications.NotificationChannelId.REMINDERS,
                        com.h2ok.prannsss.app.notifications.AlertTarget.BUYER_SCHEDULES, null, "t", "b", 1),
                shown::add, () -> true, Clock.fixed(now, ZoneOffset.UTC), new FakeNotificationPrefs());
        TestListenableWorkerBuilder<ReminderWorker> builder = TestListenableWorkerBuilder.from(context,
                ReminderWorker.class).setWorkerFactory(new WorkerFactory() {
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                            @NonNull String workerClassName, @NonNull WorkerParameters parameters) {
                        return new ReminderWorker(appContext, parameters, job);
                    }
                });
        if (fireAt != null) {
            builder.setInputData(ReminderWorker.fireInput(fireAt));
        }
        return builder.build();
    }
}
