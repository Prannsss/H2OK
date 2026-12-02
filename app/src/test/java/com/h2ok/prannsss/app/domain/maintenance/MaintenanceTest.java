package com.h2ok.prannsss.app.domain.maintenance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

public class MaintenanceTest {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");
    private static final Instant STAMP = Instant.parse("2026-12-01T00:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private static MaintenanceTask.Builder builder() {
        return new MaintenanceTask.Builder().name("Filter change").intervalDays(30).nextDue(TODAY)
                .createdAt(STAMP).updatedAt(STAMP);
    }

    private static MaintenanceTask task(String id, String name, LocalDate due) {
        return builder().id(id).name(name).nextDue(due).build();
    }

    private static Clock at(String manilaTime) {
        return Clock.fixed(LocalDateTime.parse(manilaTime).atZone(MANILA).toInstant(), ZoneOffset.UTC);
    }

    private static Instant manila(String manilaTime) {
        return LocalDateTime.parse(manilaTime).atZone(MANILA).toInstant();
    }

    // --- MaintenanceTask ---

    @Test
    public void aTaskHasANewIdUntilSaved() {
        MaintenanceTask t = builder().build();
        assertEquals(MaintenanceTask.NEW_ID, t.getId());
        assertEquals("new", MaintenanceTask.NEW_ID);
        assertNull(t.getLastDone());
        assertNull(t.getNote());
    }

    @Test
    public void theNameIsCleanedAsSingleLineAndMustNotBeBlank() {
        assertEquals("UV lamp check", builder().name("  UV   lamp \n check ").build().getName());
        assertThrows(IllegalArgumentException.class, () -> builder().name("   ").build());
        assertThrows(IllegalArgumentException.class, () -> builder().name("x".repeat(61)).build());
    }

    @Test
    public void theIntervalIsOneToThreeHundredSixtyFiveDays() {
        assertEquals(1, builder().intervalDays(1).build().getIntervalDays());
        assertEquals(365, builder().intervalDays(365).build().getIntervalDays());
        assertThrows(IllegalArgumentException.class, () -> builder().intervalDays(0).build());
        assertThrows(IllegalArgumentException.class, () -> builder().intervalDays(366).build());
    }

    @Test
    public void theNoteIsCleanedAndAtMost200Characters() {
        assertEquals("Use the blue cartridge", builder().note("  Use  the blue cartridge ").build().getNote());
        assertNull(builder().note("  ").build().getNote());
        assertEquals(200, builder().note("n".repeat(200)).build().getNote().length());
        assertThrows(IllegalArgumentException.class, () -> builder().note("n".repeat(201)).build());
    }

    @Test
    public void nextDueAndTimesAreRequired() {
        assertThrows(NullPointerException.class,
                () -> new MaintenanceTask.Builder().name("a").intervalDays(7).createdAt(STAMP).updatedAt(STAMP)
                        .build());
        assertThrows(NullPointerException.class,
                () -> new MaintenanceTask.Builder().name("a").intervalDays(7).nextDue(TODAY).build());
    }

    @Test
    public void toBuilderCopiesAndEqualsFollowsValues() {
        MaintenanceTask t = builder().id("t1").lastDone(TODAY.minusDays(30)).note("n").build();
        assertEquals(t, t.toBuilder().build());
        assertEquals(t.hashCode(), t.toBuilder().build().hashCode());
        assertNotEquals(t, t.toBuilder().intervalDays(7).build());
        assertTrue(t.toString().contains("Filter change"));
    }

    // --- DueStatus ---

    @Test
    public void overdueWhenTheDueDateIsBeforeToday() {
        assertEquals(DueStatus.OVERDUE, DueStatus.of(TODAY.minusDays(1), TODAY));
        assertEquals(DueStatus.OVERDUE, DueStatus.of(TODAY.minusDays(100), TODAY));
    }

    @Test
    public void dueSoonFromTodayThroughThreeDaysAhead() {
        assertEquals(DueStatus.DUE_SOON, DueStatus.of(TODAY, TODAY));
        assertEquals(DueStatus.DUE_SOON, DueStatus.of(TODAY.plusDays(1), TODAY));
        assertEquals(DueStatus.DUE_SOON, DueStatus.of(TODAY.plusDays(3), TODAY));
    }

    @Test
    public void okFromFourDaysAhead() {
        assertEquals(DueStatus.OK, DueStatus.of(TODAY.plusDays(4), TODAY));
        assertEquals(DueStatus.OK, DueStatus.of(TODAY.plusDays(60), TODAY));
    }

    @Test
    public void statusOfATaskUsesItsDueDate() {
        assertEquals(DueStatus.OVERDUE, DueStatus.of(task("t", "a", TODAY.minusDays(2)), TODAY));
        assertEquals(DueStatus.OK, DueStatus.of(task("t", "a", TODAY.plusDays(10)), TODAY));
    }

    // --- NextDue ---

    @Test
    public void nextDueIsTheDoneDayPlusTheInterval() {
        MaintenanceTask filter = builder().intervalDays(30).build();
        assertEquals(LocalDate.of(2026, 12, 31), NextDue.afterDone(filter, TODAY));
        assertEquals(LocalDate.of(2027, 1, 30), NextDue.afterDone(filter, LocalDate.of(2026, 12, 31)));
        assertEquals(LocalDate.of(2026, 12, 8), NextDue.afterDone(builder().intervalDays(7).build(), TODAY));
    }

    @Test
    public void nextDueCountsFromTheDayItWasDoneNotFromTheOldDueDate() {
        MaintenanceTask late = builder().intervalDays(7).nextDue(TODAY.minusDays(10)).build();
        assertEquals(TODAY.plusDays(7), NextDue.afterDone(late, TODAY));
    }

    @Test
    public void markDoneSetsLastDoneNextDueAndTheChangeTime() {
        MaintenanceTask t = builder().id("t1").intervalDays(7).nextDue(TODAY.minusDays(2)).build();
        Instant now = STAMP.plusSeconds(3_600);
        MaintenanceTask done = NextDue.markDone(t, TODAY, now);
        assertEquals(TODAY, done.getLastDone());
        assertEquals(TODAY.plusDays(7), done.getNextDue());
        assertEquals(now, done.getUpdatedAt());
        assertEquals(STAMP, done.getCreatedAt());
        assertEquals("t1", done.getId());
        assertEquals(DueStatus.OK, DueStatus.of(done, TODAY));
    }

    // --- Presets ---

    @Test
    public void presetsAreFilterSanitationAndUvLamp() {
        List<MaintenanceTask> presets = MaintenancePresets.create(TODAY, STAMP);
        assertEquals(3, presets.size());
        assertEquals("Filter change", presets.get(0).getName());
        assertEquals(30, presets.get(0).getIntervalDays());
        assertEquals("Sanitation", presets.get(1).getName());
        assertEquals(7, presets.get(1).getIntervalDays());
        assertEquals("UV lamp check", presets.get(2).getName());
        assertEquals(90, presets.get(2).getIntervalDays());
        for (MaintenanceTask preset : presets) {
            assertEquals(MaintenanceTask.NEW_ID, preset.getId());
            assertNull(preset.getLastDone());
            assertEquals(TODAY.plusDays(preset.getIntervalDays()), preset.getNextDue());
        }
    }

    // --- Reminder planner ---

    @Test
    public void aTaskDueTodayIsRemindedAtEightThisMorningIfItIsStillEarlier() {
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(task("t1", "Filter", TODAY)),
                at("2026-12-01T07:00:00"));
        assertEquals(manila("2026-12-01T08:00:00"), r.getAt());
        assertEquals(1, r.getTasks().size());
    }

    @Test
    public void aFutureTaskIsRemindedOnItsDueDateAtEight() {
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(
                List.of(task("t1", "Filter", LocalDate.of(2026, 12, 10))), at("2026-12-01T12:00:00"));
        assertEquals(manila("2026-12-10T08:00:00"), r.getAt());
    }

    @Test
    public void aTaskDueTodayAfterEightIsRemindedAtTheNextEight() {
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(task("t1", "Filter", TODAY)),
                at("2026-12-01T09:00:00"));
        assertEquals(manila("2026-12-02T08:00:00"), r.getAt());
    }

    @Test
    public void atExactlyEightTheReminderThatJustFiredIsNotRepeated() {
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(task("t1", "Filter", TODAY)),
                at("2026-12-01T08:00:00"));
        assertEquals(manila("2026-12-02T08:00:00"), r.getAt());
    }

    @Test
    public void anOverdueTaskIsRemindedAtTheNextEight() {
        MaintenanceTask overdue = task("t1", "Filter", TODAY.minusDays(20));
        assertEquals(manila("2026-12-01T08:00:00"),
                MaintenanceReminderPlanner.nextReminder(List.of(overdue), at("2026-12-01T06:30:00")).getAt());
        assertEquals(manila("2026-12-02T08:00:00"),
                MaintenanceReminderPlanner.nextReminder(List.of(overdue), at("2026-12-01T18:00:00")).getAt());
    }

    @Test
    public void theEarliestReminderWinsAndTasksAtTheSameMomentAreGrouped() {
        MaintenanceTask overdueA = task("a", "Sanitation", TODAY.minusDays(3));
        MaintenanceTask overdueB = task("b", "Filter change", TODAY.minusDays(9));
        MaintenanceTask later = task("c", "UV lamp", TODAY.plusDays(40));
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(later, overdueA, overdueB),
                at("2026-12-01T12:00:00"));
        assertEquals(manila("2026-12-02T08:00:00"), r.getAt());
        assertEquals(List.of("b", "a"), List.of(r.getTasks().get(0).getId(), r.getTasks().get(1).getId()));
    }

    @Test
    public void anOverdueTaskAndOneDueTomorrowShareTheNextEight() {
        MaintenanceTask overdue = task("a", "Sanitation", TODAY.minusDays(1));
        MaintenanceTask tomorrow = task("b", "Filter", TODAY.plusDays(1));
        // Overdue goes to the next 8 AM (tomorrow 8:00), the same moment as the task due tomorrow.
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(tomorrow, overdue),
                at("2026-12-01T09:00:00"));
        assertEquals(manila("2026-12-02T08:00:00"), r.getAt());
        assertEquals(2, r.getTasks().size());
    }

    @Test
    public void noTasksMeansNoReminder() {
        assertNull(MaintenanceReminderPlanner.nextReminder(List.of(), at("2026-12-01T09:00:00")));
    }

    @Test
    public void theTimeOfDayCanBeChanged() {
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(task("t1", "Filter", TODAY)),
                at("2026-12-01T09:00:00"), LocalTime.of(18, 30));
        assertEquals(manila("2026-12-01T18:30:00"), r.getAt());
    }

    @Test
    public void markingDoneMovesTheReminder() {
        MaintenanceTask t = builder().id("t1").intervalDays(7).nextDue(TODAY.minusDays(2)).build();
        Clock clock = at("2026-12-01T09:00:00");
        MaintenanceTask done = NextDue.markDone(t, TODAY, clock.instant());
        MaintenanceReminder r = MaintenanceReminderPlanner.nextReminder(List.of(done), clock);
        assertEquals(manila("2026-12-08T08:00:00"), r.getAt());
    }
}
