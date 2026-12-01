package com.h2ok.prannsss.app.domain.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OccurrencePlannerTest {

    private static final Instant NOW = ScheduleFixtures.NOW; // Monday 30 Nov 2026, 09:00 Manila
    private final OccurrencePlanner planner = new OccurrencePlanner(ScheduleFixtures.pricer());
    private final StationSettings settings = AppOrderFixtures.settings();
    private final Catalog catalog = SeedCatalog.catalog();

    private OccurrencePlan plan(Instant now, Set<String> existing, Schedule... schedules) {
        return planner.plan(List.of(schedules), now, settings, catalog, ScheduleFixtures.customers(), existing);
    }

    @Test
    public void createsTomorrowsOrderWithTheFixedId() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.TUESDAY);
        OccurrencePlan plan = plan(NOW, Set.of(), s);
        assertEquals(1, plan.getToCreate().size());
        assertEquals("sched_abc_20261201", plan.getToCreate().get(0).getOrderId());
        assertEquals(ScheduleFixtures.TOMORROW, plan.getToCreate().get(0).getDate());
        assertTrue(plan.getSkips().isEmpty());
    }

    @Test
    public void isIdempotentWhenTheOrderExists() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.TUESDAY);
        assertTrue(plan(NOW, Set.of("sched_abc_20261201"), s).isEmpty());
    }

    @Test
    public void closedDayIsSkippedWithAReason() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.SATURDAY);
        Instant friday = Instant.parse("2026-12-04T01:00:00Z");
        OccurrencePlan plan = plan(friday, Set.of(), s);
        assertTrue(plan.getToCreate().isEmpty());
        assertEquals(1, plan.getSkips().size());
        assertEquals(SkipReason.STATION_CLOSED, plan.getSkips().get(0).getReason());
        assertEquals(LocalDate.of(2026, 12, 5), plan.getSkips().get(0).getDate());
        assertEquals("skip_abc_20261205", plan.getSkips().get(0).getNotificationId());
    }

    @Test
    public void closedTodayOverrideDoesNotAffectTomorrow() {
        StationSettings closedToday = settings.toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY).overrideDate(ScheduleFixtures.TODAY).build();
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.TUESDAY);
        assertEquals(1, planner.plan(List.of(s), NOW, closedToday, catalog, ScheduleFixtures.customers(), Set.of())
                .getToCreate().size());
    }

    @Test
    public void windowOutsideHoursIsSkipped() {
        DeliverySlot evening = DeliverySlot.of(LocalTime.of(17, 0), LocalTime.of(19, 0));
        List<DeliverySlot> slots = new ArrayList<>(settings.getSlots());
        slots.add(evening);
        StationSettings withEvening = settings.toBuilder().slots(slots).build();
        Schedule s = ScheduleFixtures.withSlot("abc", DayOfWeek.TUESDAY, evening);
        OccurrencePlan plan = planner.plan(List.of(s), NOW, withEvening, catalog, ScheduleFixtures.customers(),
                Set.of());
        assertEquals(SkipReason.OUTSIDE_HOURS, plan.getSkips().get(0).getReason());
    }

    @Test
    public void windowThatIsNoLongerAStationSlotIsSkipped() {
        DeliverySlot early = DeliverySlot.of(LocalTime.of(6, 0), LocalTime.of(8, 0));
        Schedule s = ScheduleFixtures.withSlot("abc", DayOfWeek.TUESDAY, early);
        assertEquals(SkipReason.SLOT_REMOVED, plan(NOW, Set.of(), s).getSkips().get(0).getReason());
    }

    @Test
    public void itemThatIsNotOfferedIsSkipped() {
        Schedule s = ScheduleFixtures.builder("abc", Set.of(DayOfWeek.TUESDAY))
                .items(ScheduleItems.of(Map.of(SeedCatalog.JUG4, 2), SeedCatalog.MINERAL, Map.of())).build();
        assertEquals(SkipReason.NOT_OFFERED, plan(NOW, Set.of(), s).getSkips().get(0).getReason());
    }

    @Test
    public void missingCustomerIsSkipped() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.TUESDAY);
        OccurrencePlan plan = planner.plan(List.of(s), NOW, settings, catalog, Map.of(), Set.of());
        assertEquals(SkipReason.CUSTOMER_MISSING, plan.getSkips().get(0).getReason());
    }

    @Test
    public void missedTodayIsCaughtUpBeforeItsWindowStarts() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.MONDAY); // window 10:00, now 09:00
        OccurrencePlan plan = plan(NOW, Set.of(), s);
        assertEquals("sched_abc_20261130", plan.getToCreate().get(0).getOrderId());
    }

    @Test
    public void missedTodayIsSkippedOnceTheWindowIsTooClose() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.MONDAY);
        Instant late = Instant.parse("2026-11-30T01:45:00Z"); // 09:45, less than 30 minutes before 10:00
        OccurrencePlan plan = plan(late, Set.of(), s);
        assertTrue(plan.getToCreate().isEmpty());
        assertEquals(SkipReason.WINDOW_MISSED, plan.getSkips().get(0).getReason());
    }

    @Test
    public void aScheduleCreatedTodayGetsNoMissedWindowNote() {
        Schedule s = ScheduleFixtures.builder("abc", Set.of(DayOfWeek.MONDAY))
                .createdAt(NOW).updatedAt(NOW).build();
        Instant late = Instant.parse("2026-11-30T01:45:00Z");
        assertTrue(plan(late, Set.of(), s).isEmpty());
    }

    @Test
    public void pausedAndSkippedProduceNothing() {
        Schedule paused = ScheduleFixtures.builder("p", Set.of(DayOfWeek.TUESDAY)).active(false).build();
        Schedule skipped = ScheduleFixtures.builder("q", Set.of(DayOfWeek.TUESDAY))
                .skipDate(ScheduleFixtures.TOMORROW).build();
        assertTrue(plan(NOW, Set.of(), paused, skipped).isEmpty());
    }

    @Test
    public void neverThePastNorBeyondTomorrow() {
        Schedule yesterday = ScheduleFixtures.weekly("a", DayOfWeek.SUNDAY);
        Schedule inTwoDays = ScheduleFixtures.weekly("b", DayOfWeek.WEDNESDAY);
        Schedule nextWeek = ScheduleFixtures.builder("c", Set.of(DayOfWeek.TUESDAY))
                .startDate(LocalDate.of(2026, 12, 8)).build();
        assertTrue(plan(NOW, Set.of(), yesterday, inTwoDays, nextWeek).isEmpty());
    }

    @Test
    public void ordersByDateThenScheduleId() {
        Schedule b = ScheduleFixtures.weekly("b", DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
        Schedule a = ScheduleFixtures.weekly("a", DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
        List<String> ids = new ArrayList<>();
        for (OccurrenceToCreate o : plan(NOW, Set.of(), b, a).getToCreate()) {
            ids.add(o.getOrderId());
        }
        assertEquals(List.of("sched_a_20261130", "sched_b_20261130", "sched_a_20261201", "sched_b_20261201"), ids);
    }
}
