package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceSkip;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceToCreate;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderIds;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderResult;
import com.h2ok.prannsss.app.domain.schedule.SkipReason;

import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public class FakeScheduleRepositoryTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final Clock clock = Clock.fixed(ScheduleFixtures.NOW, ZoneOffset.UTC);
    private final FakeNotificationRepository inbox = new FakeNotificationRepository();
    private final FakeScheduleRepository schedules = new FakeScheduleRepository(clock);
    private final FakeOrderRepository orders = new FakeOrderRepository(clock);

    private Schedule newSchedule() {
        return ScheduleFixtures.builder(Schedule.NEW_ID, Set.of(DayOfWeek.TUESDAY)).build();
    }

    private <T> T await(java.util.function.Consumer<com.h2ok.prannsss.app.core.Callback<T>> call) {
        AtomicReference<Result<T>> ref = new AtomicReference<>();
        call.accept(ref::set);
        return ref.get().getValue();
    }

    @Test
    public void saveCreatesThenUpdatesAndObserversSeeIt() {
        Schedule saved = await(cb -> schedules.save(newSchedule(), cb));
        assertEquals("sched1", saved.getId());
        AtomicReference<Result<List<Schedule>>> mine = new AtomicReference<>();
        schedules.observeMySchedules(AppOrderFixtures.BUYER_UID).observeForever(mine::set);
        assertEquals(1, mine.get().getValue().size());
        this.<Void>await(cb -> schedules.setActive("sched1", false, cb));
        assertFalse(mine.get().getValue().get(0).isActive());
        AtomicReference<Result<List<Schedule>>> active = new AtomicReference<>();
        schedules.observeAllActive().observeForever(active::set);
        assertTrue(active.get().getValue().isEmpty());
        this.<Void>await(cb -> schedules.setSkipDate("sched1", LocalDate.of(2026, 12, 8), cb));
        assertEquals(LocalDate.of(2026, 12, 8), schedules.getAll().get(0).getSkipDate());
        this.<Void>await(cb -> schedules.delete("sched1", cb));
        assertTrue(mine.get().getValue().isEmpty());
    }

    @Test
    public void unknownScheduleIsNotFoundAndFailuresPropagate() {
        AtomicReference<Result<Void>> ref = new AtomicReference<>();
        schedules.setActive("nope", true, ref::set);
        assertEquals(AppError.Kind.NOT_FOUND, ref.get().getError().getKind());
        schedules.setFailure(AppError.of(AppError.Kind.NETWORK, "down"));
        schedules.delete("x", ref::set);
        assertEquals(AppError.Kind.NETWORK, ref.get().getError().getKind());
    }

    @Test
    public void creatingAScheduledOrderTwiceCreatesItOnce() {
        orders.linkNotifications(inbox);
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.TUESDAY);
        ScheduledOrderResult result = ScheduleFixtures.orderBuilder().build(
                new OccurrenceToCreate(s, ScheduleFixtures.TOMORROW), SeedCatalog.catalog(),
                AppOrderFixtures.settings(), ScheduleFixtures.customer());
        boolean first = await(cb -> orders.createScheduledOrder(result.getOrder(), result.getNotice(), cb));
        boolean second = await(cb -> orders.createScheduledOrder(result.getOrder(), result.getNotice(), cb));
        assertTrue(first);
        assertFalse(second);
        List<Order> mine = await(cb -> {
            AtomicReference<Result<List<Order>>> ref = new AtomicReference<>();
            orders.observeMyOrders(AppOrderFixtures.BUYER_UID).observeForever(ref::set);
            cb.onResult(ref.get());
        });
        assertEquals(1, mine.size());
        assertEquals("WR-0001", mine.get(0).getNumber().getValue());
        assertEquals(Set.of("sched_abc_20261201"), ScheduledOrderIds.of(mine));
        List<BuyerNotification> notes = inbox.getAll(AppOrderFixtures.BUYER_UID);
        assertEquals(1, notes.size());
        assertTrue(notes.get(0).getBody().contains("WR-0001"));
        AtomicReference<Result<List<Order>>> queue = new AtomicReference<>();
        orders.observeQueue().observeForever(queue::set);
        assertEquals(1, queue.get().getValue().size());
    }

    @Test
    public void createScheduledOrderRejectsOtherOrders() {
        AtomicReference<Result<Boolean>> ref = new AtomicReference<>();
        orders.createScheduledOrder(AppOrderFixtures.placedDelivery(), null, ref::set);
        assertEquals(AppError.Kind.INVALID_INPUT, ref.get().getError().getKind());
    }

    @Test
    public void defaultCreateScheduledOrderFailsUnknown() {
        OrderRepository bare = new OrderRepository() {
            @Override
            public void recordSale(com.h2ok.prannsss.app.domain.model.Order order,
                    List<com.h2ok.prannsss.app.domain.model.StockMovement> m,
                    com.h2ok.prannsss.app.domain.model.CreditEntry c,
                    com.h2ok.prannsss.app.core.Callback<Order> cb) {
            }

            @Override
            public androidx.lifecycle.LiveData<Result<List<Order>>> observeTodaySales(java.time.ZoneId zone) {
                return null;
            }

            @Override
            public androidx.lifecycle.LiveData<Result<Order>> observeOrder(String id) {
                return null;
            }

            @Override
            public void voidSale(Order o, com.h2ok.prannsss.app.domain.model.VoidReason r, String n,
                    com.h2ok.prannsss.app.core.Callback<Void> cb) {
            }

            @Override
            public void assignPendingNumbers(com.h2ok.prannsss.app.core.Callback<Integer> cb) {
            }
        };
        AtomicReference<Result<Boolean>> ref = new AtomicReference<>();
        bare.createScheduledOrder(AppOrderFixtures.placedDelivery(), null, ref::set);
        assertEquals(AppError.Kind.UNKNOWN, ref.get().getError().getKind());
    }

    @Test
    public void skipNotesAreWrittenOnceWithTheirFixedId() {
        schedules.linkNotifications(inbox);
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.SATURDAY);
        OccurrenceSkip skip = new OccurrenceSkip(s, LocalDate.of(2026, 12, 5), SkipReason.STATION_CLOSED);
        StatusNotice notice = StatusNotice.skipped(skip);
        boolean first = await(cb -> schedules.recordSkip(skip, notice, cb));
        boolean second = await(cb -> schedules.recordSkip(skip, notice, cb));
        assertTrue(first);
        assertFalse(second);
        assertEquals(1, inbox.getAll(AppOrderFixtures.BUYER_UID).size());
        assertEquals("skip_abc_20261205", inbox.getAll(AppOrderFixtures.BUYER_UID).get(0).getId());
    }

    @Test
    public void scheduledOrderIdsRoundTrip() {
        assertEquals("sched_abc_20261201", ScheduledOrderIds.idFor("abc", LocalDate.of(2026, 12, 1)));
        assertEquals(LocalDate.of(2026, 12, 1), ScheduledOrderIds.dateOf("sched_abc_20261201").orElseThrow());
        assertTrue(ScheduledOrderIds.dateOf("order1").isEmpty());
        assertEquals(Set.of(LocalDate.of(2026, 12, 1)),
                ScheduledOrderIds.datesOf("abc", List.of("sched_abc_20261201", "sched_abcd_20261202")));
    }
}
