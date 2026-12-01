package com.h2ok.prannsss.app.domain.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public class ReminderPlannerTest {

    private final ReminderPlanner planner = new ReminderPlanner();
    private final Catalog catalog = SeedCatalog.catalog();
    private final StationSettings settings = AppOrderFixtures.settings(); // reminder 19:00
    // Monday 30 Nov 2026, 09:00 Manila
    private final Instant now = ScheduleFixtures.NOW;

    private List<Reminder> next(List<Schedule> schedules, List<Order> orders, Instant at) {
        return planner.nextBatch(schedules, orders, catalog, settings, at);
    }

    @Test
    public void remindsTheEveningBeforeAtTheReminderTime() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY);
        List<Reminder> batch = next(List.of(s), List.of(), now);
        assertEquals(1, batch.size());
        Reminder r = batch.get(0);
        assertEquals(Instant.parse("2026-11-30T11:00:00Z"), r.getRemindAt()); // Mon 19:00 Manila
        assertEquals(LocalDate.of(2026, 12, 1), r.getDeliveryDate());
        assertEquals(Fulfilment.DELIVERY, r.getFulfilment());
        assertEquals("10:00–12:00", r.getWindow());
        assertEquals(1, r.getItems().size());
        assertEquals("Round 5-gal Purified", r.getItems().get(0).getName());
        assertEquals(3, r.getItems().get(0).getQuantity());
    }

    @Test
    public void ifTodaysReminderTimeHasPassedTheNextOneIsUsed() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY, DayOfWeek.THURSDAY);
        Instant after7pm = Instant.parse("2026-11-30T11:30:00Z");
        Reminder r = next(List.of(s), List.of(), after7pm).get(0);
        assertEquals(LocalDate.of(2026, 12, 3), r.getDeliveryDate());
        assertEquals(Instant.parse("2026-12-02T11:00:00Z"), r.getRemindAt());
    }

    @Test
    public void usesTheStationsReminderTime() {
        StationSettings eight = settings.toBuilder().reminderTime(java.time.LocalTime.of(20, 0)).build();
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY);
        assertEquals(Instant.parse("2026-11-30T12:00:00Z"),
                planner.nextBatch(List.of(s), List.of(), catalog, eight, now).get(0).getRemindAt());
    }

    @Test
    public void nothingForAPausedSchedule() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.TUESDAY)).active(false).build();
        assertTrue(next(List.of(s), List.of(), now).isEmpty());
    }

    @Test
    public void theSkipDateHasNoReminderButTheNextDeliveryDoes() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.TUESDAY)).skipDate(LocalDate.of(2026, 12, 1))
                .build();
        assertEquals(LocalDate.of(2026, 12, 8), next(List.of(s), List.of(), now).get(0).getDeliveryDate());
    }

    @Test
    public void nothingWhenThereIsNoSchedule() {
        assertTrue(next(List.of(), List.of(), now).isEmpty());
    }

    @Test
    public void anExistingOrderProvidesTheContentAndIsNotRemindedTwice() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY);
        Order order = ScheduleFixtures.orderBuilder()
                .build(new OccurrenceToCreate(s, LocalDate.of(2026, 12, 1)), catalog, settings,
                        ScheduleFixtures.customer()).getOrder();
        List<Reminder> all = planner.upcoming(List.of(s), List.of(order), catalog, settings, now);
        assertEquals(1, all.stream().filter(r -> r.getDeliveryDate().equals(LocalDate.of(2026, 12, 1))).count());
        assertEquals(order.getId(), all.get(0).getOrderId());
    }

    @Test
    public void aCancelledOrderIsNotRemindedAndNotReplacedByTheSchedule() {
        Schedule s = ScheduleFixtures.weekly("s1", DayOfWeek.TUESDAY);
        Order order = ScheduleFixtures.orderBuilder()
                .build(new OccurrenceToCreate(s, LocalDate.of(2026, 12, 1)), catalog, settings,
                        ScheduleFixtures.customer()).getOrder().cancelled(now);
        List<Reminder> all = planner.upcoming(List.of(s), List.of(order), catalog, settings, now);
        assertTrue(all.stream().noneMatch(r -> r.getDeliveryDate().equals(LocalDate.of(2026, 12, 1))));
        assertEquals(LocalDate.of(2026, 12, 8), all.get(0).getDeliveryDate());
    }

    @Test
    public void schedulesOnTheSameDayShareOneReminderMoment() {
        Schedule a = ScheduleFixtures.weekly("a", DayOfWeek.TUESDAY);
        Schedule b = ScheduleFixtures.weekly("b", DayOfWeek.TUESDAY);
        assertEquals(2, next(List.of(b, a), List.of(), now).size());
    }

    @Test
    public void everyOtherWeekLooksFarEnough() {
        Schedule s = ScheduleFixtures.builder("s1", Set.of(DayOfWeek.WEDNESDAY)).intervalWeeks(2)
                .startDate(LocalDate.of(2026, 12, 9)).build();
        assertEquals(LocalDate.of(2026, 12, 9), next(List.of(s), List.of(), now).get(0).getDeliveryDate());
    }
}
