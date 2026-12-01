package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** The WorkManager side of the jobs: what is queued, with which rules, and what a cancel removes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class WorkManagerWiringTest {

    private static final Instant NOW = Instant.parse("2026-11-30T01:00:00Z");

    private final Context context = ApplicationProvider.getApplicationContext();
    private WorkManager manager;

    @Before
    public void setUp() {
        Configuration configuration = new Configuration.Builder()
                .setExecutor(new SynchronousExecutor()).setTaskExecutor(new SynchronousExecutor()).build();
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration);
        manager = WorkManager.getInstance(context);
    }

    private List<WorkInfo> live(String name) throws ExecutionException, InterruptedException {
        List<WorkInfo> live = new ArrayList<>();
        for (WorkInfo info : manager.getWorkInfosForUniqueWork(name).get()) {
            if (!info.getState().isFinished()) {
                live.add(info);
            }
        }
        return live;
    }

    /** The reminder plan has no constraints, so the test driver may already have run it. */
    private List<WorkInfo> notCancelled(String name) throws ExecutionException, InterruptedException {
        List<WorkInfo> found = new ArrayList<>();
        for (WorkInfo info : manager.getWorkInfosForUniqueWork(name).get()) {
            if (info.getState() != WorkInfo.State.CANCELLED) {
                found.add(info);
            }
        }
        return found;
    }

    @Test
    public void theDailyRunIsQueuedOnceWithANetworkRule() throws Exception {
        WorkManagerJobScheduler scheduler = new WorkManagerJobScheduler(context);

        scheduler.enqueueDaily();
        scheduler.enqueueDaily();

        List<WorkInfo> daily = live(WorkNames.DAILY_ORDERS);
        assertEquals(1, daily.size());
        assertEquals(NetworkType.CONNECTED, daily.get(0).getConstraints().getRequiredNetworkType());
        assertTrue(daily.get(0).getTags().contains(ScheduleOrderWorker.class.getName()));
    }

    @Test
    public void runNowQueuesAnOrderRunAndAReminderPlanAndReplacesEarlierOnes() throws Exception {
        WorkManagerJobScheduler scheduler = new WorkManagerJobScheduler(context);

        scheduler.runNow();
        scheduler.runNow();

        assertEquals(1, live(WorkNames.ORDERS_NOW).size());
        assertEquals(NetworkType.CONNECTED, live(WorkNames.ORDERS_NOW).get(0).getConstraints()
                .getRequiredNetworkType());
        assertEquals(1, notCancelled(WorkNames.REMINDER_PLAN).size());
    }

    @Test
    public void cancelAllRemovesEveryQueuedWork() throws Exception {
        WorkManagerJobScheduler scheduler = new WorkManagerJobScheduler(context);
        WorkManagerReminderQueue queue = new WorkManagerReminderQueue(context);
        scheduler.enqueueDaily();
        scheduler.runNow();
        queue.scheduleFire(NOW.plusSeconds(3600), NOW);

        scheduler.cancelAll();

        assertTrue(live(WorkNames.DAILY_ORDERS).isEmpty());
        assertTrue(live(WorkNames.ORDERS_NOW).isEmpty());
        assertTrue(live(WorkNames.REMINDER_PLAN).isEmpty());
        assertTrue(live(WorkNames.REMINDER_FIRE).isEmpty());
    }

    @Test
    public void aQueuedReminderIsReplacedByTheNextOne() throws Exception {
        WorkManagerReminderQueue queue = new WorkManagerReminderQueue(context);
        Instant first = NOW.plusSeconds(3600);
        Instant second = NOW.plusSeconds(7200);

        queue.scheduleFire(first, NOW);
        queue.scheduleFire(second, NOW);

        List<WorkInfo> waiting = live(WorkNames.REMINDER_FIRE);
        assertEquals(1, waiting.size());
        assertEquals(TimeUnit.HOURS.toMillis(2), waiting.get(0).getInitialDelayMillis());
    }

    @Test
    public void cancellingTheQueuedReminderRemovesIt() throws Exception {
        WorkManagerReminderQueue queue = new WorkManagerReminderQueue(context);
        queue.scheduleFire(NOW.plusSeconds(3600), NOW);

        queue.cancelFire();

        assertTrue(live(WorkNames.REMINDER_FIRE).isEmpty());
    }

    @Test
    public void theQueuedReminderWaitsForItsMomentAndNeedsNoNetwork() throws Exception {
        WorkManagerReminderQueue queue = new WorkManagerReminderQueue(context);

        queue.scheduleFire(NOW.plusSeconds(3600), NOW);

        WorkInfo waiting = live(WorkNames.REMINDER_FIRE).get(0);
        assertEquals(WorkInfo.State.ENQUEUED, waiting.getState());
        assertEquals(NetworkType.NOT_REQUIRED, waiting.getConstraints().getRequiredNetworkType());
        assertTrue(TimeUnit.MILLISECONDS.toSeconds(waiting.getInitialDelayMillis()) >= 3599);
        assertFalse(waiting.getInitialDelayMillis() > TimeUnit.HOURS.toMillis(2));
    }
}
