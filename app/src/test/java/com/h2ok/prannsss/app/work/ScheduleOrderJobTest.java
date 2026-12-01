package com.h2ok.prannsss.app.work;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.schedule.OccurrencePlanner;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.work.ScheduleOrderJob.Outcome;
import com.h2ok.prannsss.app.work.ScheduleOrderJob.Report;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

public class ScheduleOrderJobTest {

    private static final String TUESDAY_ORDER = "sched_s1_20261201";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private WorkFixture f;

    @Before
    public void setUp() {
        f = new WorkFixture();
    }

    private Schedule tuesday(String id) {
        return ScheduleFixtures.weekly(id, DayOfWeek.TUESDAY);
    }

    private Schedule tuesdayOfOtherBuyer(String id) {
        return ScheduleFixtures.builder(id, Set.of(DayOfWeek.TUESDAY)).buyerUid(WorkFixture.OTHER_BUYER_UID)
                .customer(WorkFixture.OTHER_BUYER_UID, "Pedro Cruz").build();
    }

    @Test
    public void ownerRunCreatesTomorrowsOrderOnce() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);

        Report first = f.job().run();
        Report second = f.job().run();

        assertEquals(Outcome.SUCCESS, first.getOutcome());
        assertEquals(1, first.getCreated());
        Order order = f.orders.getOrder(TUESDAY_ORDER);
        assertNotNull(order);
        assertEquals("s1", order.getScheduleId());
        assertEquals(1, f.inbox.getAll(WorkFixture.BUYER_UID).size());
        assertEquals(0, second.getCreated());
        assertEquals(0, second.getFailed());
        assertEquals(1, f.inbox.getAll(WorkFixture.BUYER_UID).size());
    }

    @Test
    public void ownerRunServesEveryBuyersSchedules() {
        f.schedules.seed(tuesday("s1"));
        f.schedules.seed(tuesdayOfOtherBuyer("s2"));
        f.signInAs(WorkFixture.OWNER_UID);

        Report report = f.job().run();

        assertEquals(2, report.getCreated());
        assertNotNull(f.orders.getOrder("sched_s2_20261201"));
    }

    @Test
    public void buyerRunCreatesOnlyTheirOwnOrders() {
        f.schedules.seed(tuesday("s1"));
        f.schedules.seed(tuesdayOfOtherBuyer("s2"));
        f.signInAs(WorkFixture.BUYER_UID);

        Report report = f.job().run();

        assertEquals(Outcome.SUCCESS, report.getOutcome());
        assertEquals(1, report.getCreated());
        assertNotNull(f.orders.getOrder(TUESDAY_ORDER));
        assertNull(f.orders.getOrder("sched_s2_20261201"));
    }

    @Test
    public void buyerRunAfterTheOwnersCreatesNothingMore() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);
        f.job().run();
        f.signInAs(WorkFixture.BUYER_UID);

        Report report = f.job().run();

        assertEquals(0, report.getCreated());
        assertEquals(0, report.getFailed());
        assertEquals(1, f.inbox.getAll(WorkFixture.BUYER_UID).size());
    }

    @Test
    public void anOrderTheOtherPhoneJustCreatedIsNotAnError() {
        // The owner's queue is stale (empty), so the planner proposes the order; the create finds it taken.
        FakeOrderRepository stale = new FakeOrderRepository(f.clock) {
            @Override
            public LiveData<Result<List<Order>>> observeQueue() {
                return new MutableLiveData<>(Result.success(List.of()));
            }
        };
        f.useOrders(stale);
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);

        Report first = f.job().run();
        Report second = f.job().run();

        assertEquals(1, first.getCreated());
        assertEquals(0, second.getCreated());
        assertEquals(1, second.getAlreadyExisting());
        assertEquals(Outcome.SUCCESS, second.getOutcome());
    }

    @Test
    public void aSkipIsRecordedOnceEvenWhenBothPhonesTryEveryRun() {
        DeliverySlot notOffered = DeliverySlot.of(LocalTime.of(5, 0), LocalTime.of(6, 0));
        f.schedules.seed(ScheduleFixtures.withSlot("s1", DayOfWeek.TUESDAY, notOffered));
        f.signInAs(WorkFixture.OWNER_UID);

        Report first = f.job().run();
        Report second = f.job().run();
        f.signInAs(WorkFixture.BUYER_UID);
        Report buyer = f.job().run();

        assertEquals(0, first.getCreated());
        assertEquals(1, first.getSkipsRecorded());
        assertEquals(0, second.getSkipsRecorded());
        assertEquals(0, buyer.getSkipsRecorded());
        assertEquals(1, f.inbox.getAll(WorkFixture.BUYER_UID).size());
        assertEquals("skip_s1_20261201", f.inbox.getAll(WorkFixture.BUYER_UID).get(0).getId());
        assertEquals(Outcome.SUCCESS, second.getOutcome());
    }

    @Test
    public void offlineAsksForARetryAndTouchesNothing() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);
        f.network.setOnline(false);

        Report report = f.job().run();

        assertEquals(Outcome.RETRY, report.getOutcome());
        assertNull(f.orders.getOrder(TUESDAY_ORDER));
    }

    @Test
    public void aNetworkErrorWhileCreatingAsksForARetry() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);
        f.orders.setOffline(true);

        Report report = f.job().run();

        assertEquals(Outcome.RETRY, report.getOutcome());
        assertEquals(1, report.getFailed());
        assertEquals(0, report.getCreated());
    }

    @Test
    public void loadingThatNeverFinishesAsksForARetry() {
        f.schedules.seed(tuesday("s1"));
        f.signInAs(WorkFixture.OWNER_UID);
        FakeStationRepository silent = new FakeStationRepository() {
            @Override
            public LiveData<Result<StationSettings>> observeSettings() {
                return new MutableLiveData<>();
            }
        };
        ScheduleOrderJob job = new ScheduleOrderJob(f.auth, f.users, f.schedules, f.orders, f.catalog, silent,
                f.customers, f.network, new OccurrencePlanner(ScheduleFixtures.pricer()), ScheduleFixtures.orderBuilder(), f.snapshots, f.clock);

        Report report = job.run();

        assertEquals(Outcome.RETRY, report.getOutcome());
        assertNull(f.orders.getOrder(TUESDAY_ORDER));
    }

    @Test
    public void oneFailureDoesNotStopTheOthers() {
        f.useOrders(new WorkFixture.FailingOrders(f.clock, o -> "s1".equals(o.getScheduleId()),
                AppError.of(AppError.Kind.NETWORK, "dropped")));
        f.schedules.seed(tuesday("s1"));
        f.schedules.seed(tuesdayOfOtherBuyer("s2"));
        f.signInAs(WorkFixture.OWNER_UID);

        Report report = f.job().run();

        assertEquals(1, report.getCreated());
        assertEquals(1, report.getFailed());
        assertEquals(Outcome.RETRY, report.getOutcome());
        assertNull(f.orders.getOrder(TUESDAY_ORDER));
        assertNotNull(f.orders.getOrder("sched_s2_20261201"));
    }

    @Test
    public void aFailureThatRetryingWillNotFixDoesNotAskForOne() {
        f.useOrders(new WorkFixture.FailingOrders(f.clock, o -> "s1".equals(o.getScheduleId()),
                AppError.of(AppError.Kind.PERMISSION_DENIED, "rules")));
        f.schedules.seed(tuesday("s1"));
        f.schedules.seed(tuesdayOfOtherBuyer("s2"));
        f.signInAs(WorkFixture.OWNER_UID);

        Report report = f.job().run();

        assertEquals(1, report.getCreated());
        assertEquals(1, report.getFailed());
        assertEquals(Outcome.SUCCESS, report.getOutcome());
    }

    @Test
    public void aMissingCustomerRecordBecomesASkipNote() {
        f.schedules.seed(tuesdayOfOtherBuyer("s2"));
        f.signInAs(WorkFixture.OTHER_BUYER_UID);
        Schedule dangling = ScheduleFixtures.builder("s3", Set.of(DayOfWeek.TUESDAY))
                .buyerUid(WorkFixture.OTHER_BUYER_UID).customer("ghost", "Ghost").build();
        f.schedules.seed(dangling);

        Report report = f.job().run();

        assertEquals(1, report.getCreated());
        assertEquals(1, report.getSkipsRecorded());
        assertEquals(Outcome.SUCCESS, report.getOutcome());
    }

    @Test
    public void nobodySignedInDoesNothing() {
        f.schedules.seed(tuesday("s1"));
        f.auth.setSignedIn(null, null);

        Report report = f.job().run();

        assertEquals(Outcome.SUCCESS, report.getOutcome());
        assertEquals(0, report.getCreated());
        assertNull(f.orders.getOrder(TUESDAY_ORDER));
    }

    @Test
    public void aPausedScheduleCreatesNothing() {
        Schedule paused = tuesday("s1").withActive(false, ScheduleFixtures.NOW);
        f.schedules.seed(paused);
        f.signInAs(WorkFixture.BUYER_UID);

        Report report = f.job().run();

        assertEquals(0, report.getCreated());
        assertEquals(0, report.getFailed());
    }
}
