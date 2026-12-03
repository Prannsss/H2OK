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
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.WorkerFactory;
import androidx.work.WorkerParameters;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.TestListenableWorkerBuilder;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.FakeNotificationPrefs;
import com.h2ok.prannsss.app.notifications.LowStockAlerter;
import com.h2ok.prannsss.app.notifications.LowStockPrefs;
import com.h2ok.prannsss.app.notifications.LowStockTexts;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** The low-stock job and worker as WorkManager runs them, and what the scheduler queues. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class LowStockWorkerTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Context context = ApplicationProvider.getApplicationContext();
    private WorkFixture f;
    private FakeInventoryRepository inventory;
    private final List<AlertMessage> shown = new ArrayList<>();
    private final Set<String> remembered = new HashSet<>();
    private boolean canPost = true;
    private LowStockJob job;

    @Before
    public void setUp() {
        f = new WorkFixture();
        inventory = new FakeInventoryRepository();
        LowStockPrefs prefs = new LowStockPrefs() {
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
        LowStockTexts texts = new LowStockTexts() {
            @NonNull
            @Override
            public String title(@NonNull List<InventoryItem> items) {
                return "Low stock: " + items.size();
            }

            @NonNull
            @Override
            public String body(@NonNull List<InventoryItem> items) {
                return items.get(0).getName();
            }
        };
        LowStockAlerter alerter = new LowStockAlerter(prefs, shown::add, () -> canPost, texts);
        job = new LowStockJob(f.auth, f.users, inventory, f.snapshots, alerter, new FakeNotificationPrefs());
    }

    private static InventoryItem item(String id, long onHand, long level) {
        return InventoryItem.of(id, id, QuantityUnit.PIECES, Quantity.ofUnits(onHand), Quantity.ofUnits(level),
                null);
    }

    private LowStockWorker worker(int attempt) {
        return TestListenableWorkerBuilder.from(context, LowStockWorker.class)
                .setRunAttemptCount(attempt)
                .setWorkerFactory(new WorkerFactory() {
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                            @NonNull String workerClassName, @NonNull WorkerParameters parameters) {
                        return new LowStockWorker(appContext, parameters, job);
                    }
                }).build();
    }

    @Test
    public void theOwnersWorkerAnnouncesAnItemUnderItsLevelOnceWithTheAppClosed() {
        inventory.putItem(item("caps", 12, 50));
        f.signInAs(WorkFixture.OWNER_UID);

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());
        assertEquals(1, shown.size());

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());
        assertEquals("a second run finds nothing new", 1, shown.size());
    }

    @Test
    public void theWorkerStaysQuietWhenNothingIsLow() {
        inventory.putItem(item("caps", 80, 50));
        f.signInAs(WorkFixture.OWNER_UID);

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertTrue(shown.isEmpty());
    }

    @Test
    public void aBuyerPhoneNeverReadsOrNotifies() {
        inventory.putItem(item("caps", 1, 50));
        f.signInAs(WorkFixture.BUYER_UID);

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertTrue(shown.isEmpty());
        assertTrue(remembered.isEmpty());
    }

    @Test
    public void nobodySignedInDoesNothing() {
        inventory.putItem(item("caps", 1, 50));

        assertEquals(ListenableWorker.Result.success(), worker(0).doWork());

        assertTrue(shown.isEmpty());
    }

    @Test
    public void withoutPermissionTheItemIsStillAnnouncedByALaterRun() {
        inventory.putItem(item("caps", 12, 50));
        f.signInAs(WorkFixture.OWNER_UID);
        canPost = false;
        worker(0).doWork();
        assertTrue(shown.isEmpty());

        canPost = true;
        worker(0).doWork();

        assertEquals(1, shown.size());
    }

    @Test
    public void aProfileThatCannotBeReadAsksForARetryUntilTheLastAttempt() {
        inventory.putItem(item("caps", 12, 50));
        f.signInAs(WorkFixture.OWNER_UID);
        f.users.emitError(WorkFixture.OWNER_UID, com.h2ok.prannsss.app.core.AppError.of(
                com.h2ok.prannsss.app.core.AppError.Kind.NETWORK, "offline"));

        assertEquals(ListenableWorker.Result.retry(), worker(0).doWork());
        assertEquals(ListenableWorker.Result.success(), worker(LowStockWorker.MAX_ATTEMPTS).doWork());
        assertTrue(shown.isEmpty());
    }

    @Test
    public void theSchedulerQueuesOneUniquePeriodicWorkAndCancelRemovesIt()
            throws ExecutionException, InterruptedException {
        androidx.work.Configuration configuration = new Configuration.Builder()
                .setExecutor(new SynchronousExecutor()).setTaskExecutor(new SynchronousExecutor()).build();
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration);
        WorkManager manager = WorkManager.getInstance(context);
        WorkManagerLowStockScheduler scheduler = new WorkManagerLowStockScheduler(context);

        scheduler.enqueueDaily();
        scheduler.enqueueDaily();

        List<WorkInfo> infos = manager.getWorkInfosForUniqueWork(WorkNames.LOW_STOCK_DAILY).get();
        assertEquals(1, infos.size());
        assertFalse(infos.get(0).getState().isFinished());
        assertEquals(TimeUnit.HOURS.toMillis(WorkManagerLowStockScheduler.PERIOD_HOURS),
                infos.get(0).getPeriodicityInfo().getRepeatIntervalMillis());
        assertEquals(NetworkType.NOT_REQUIRED, infos.get(0).getConstraints().getRequiredNetworkType());

        scheduler.cancel();

        assertTrue(manager.getWorkInfosForUniqueWork(WorkNames.LOW_STOCK_DAILY).get().get(0).getState()
                .isFinished());
    }
}
