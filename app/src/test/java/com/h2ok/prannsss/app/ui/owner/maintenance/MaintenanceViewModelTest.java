package com.h2ok.prannsss.app.ui.owner.maintenance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.domain.maintenance.DueStatus;
import com.h2ok.prannsss.app.domain.maintenance.MaintenancePresets;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class MaintenanceViewModelTest {

    /** 2026-12-02 09:00 in Manila. */
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private MutableClock clock;
    private CountingRepository repository;
    private FakeNetworkStatus network;
    private UiState<MaintenanceContent> latest;
    private MaintenanceResult lastResult;
    private MaintenanceMessage lastFailure;
    private boolean sheetClosed;

    @Before
    public void setUp() {
        clock = new MutableClock(NOW);
        repository = new CountingRepository(clock);
        network = new FakeNetworkStatus();
    }

    private MaintenanceViewModel open() {
        MaintenanceViewModel viewModel = new MaintenanceViewModel(repository, network, clock);
        viewModel.getState().observeForever(state -> latest = state);
        viewModel.getResults().observeForever(event -> {
            MaintenanceResult result = event == null ? null : event.consume();
            if (result != null) {
                lastResult = result;
            }
        });
        viewModel.getFailures().observeForever(event -> {
            MaintenanceMessage message = event == null ? null : event.consume();
            if (message != null) {
                lastFailure = message;
            }
        });
        viewModel.getCloseSheet().observeForever(event -> {
            if (event != null && event.consume() != null) {
                sheetClosed = true;
            }
        });
        return viewModel;
    }

    private static MaintenanceTask task(String id, String name, int days, LocalDate lastDone, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(id).name(name).intervalDays(days).lastDone(lastDone)
                .nextDue(nextDue).createdAt(NOW).updatedAt(NOW).build();
    }

    private MaintenanceContent data() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    // ---- Seeding ----

    @Test
    public void openingAnEmptyListCreatesTheStartingTasksOnce() {
        open();

        assertEquals(1, repository.seedCalls);
        assertEquals(3, data().getRows().size());
        assertEquals(MaintenancePresets.SANITATION, data().getRows().get(0).getTask().getName());
    }

    @Test
    public void openingAListThatHasTasksDoesNotChangeThem() {
        repository.putTask(task("t1", "Own task", 10, null, TODAY.plusDays(10)));

        open();

        assertEquals(1, data().getRows().size());
    }

    @Test
    public void aFailedSeedShowsAQuietRetryAndTheListStillWorks() {
        repository.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        MaintenanceViewModel viewModel = open();

        assertTrue(viewModel.getSeedFailed().getValue());
        assertTrue(data().isEmpty());

        repository.setFailure(null);
        viewModel.retrySeed();

        assertFalse(viewModel.getSeedFailed().getValue());
        assertEquals(3, data().getRows().size());
        assertEquals(2, repository.seedCalls);
    }

    @Test
    public void offlineTheSeedIsNotTriedAndRetryWorksOnceBackOnline() {
        network.setOnline(false);
        MaintenanceViewModel viewModel = open();

        assertTrue(viewModel.getSeedFailed().getValue());
        assertEquals(0, repository.seedCalls);

        network.setOnline(true);
        viewModel.retrySeed();

        assertFalse(viewModel.getSeedFailed().getValue());
        assertEquals(1, repository.seedCalls);
    }

    // ---- Sort and status ----

    @Test
    public void tasksAreSortedByNextDueThenName() {
        repository.putTask(task("a", "Zebra", 30, null, TODAY.plusDays(5)));
        repository.putTask(task("b", "Alpha", 30, null, TODAY.plusDays(5)));
        repository.putTask(task("c", "Late", 30, null, TODAY.minusDays(2)));
        open();

        List<MaintenanceRow> rows = data().getRows();
        assertEquals("Late", rows.get(0).getTask().getName());
        assertEquals("Alpha", rows.get(1).getTask().getName());
        assertEquals("Zebra", rows.get(2).getTask().getName());
    }

    @Test
    public void statusChipsAtTheBoundaries() {
        repository.putTask(task("yesterday", "Yesterday", 30, null, TODAY.minusDays(1)));
        repository.putTask(task("today", "Today", 30, null, TODAY));
        repository.putTask(task("day3", "In 3 days", 30, null, TODAY.plusDays(3)));
        repository.putTask(task("day4", "In 4 days", 30, null, TODAY.plusDays(4)));
        open();

        assertEquals(DueStatus.OVERDUE, rowOf("yesterday").getStatus());
        assertEquals(DueStatus.DUE_SOON, rowOf("today").getStatus());
        assertEquals(DueStatus.DUE_SOON, rowOf("day3").getStatus());
        assertEquals(DueStatus.OK, rowOf("day4").getStatus());
    }

    @Test
    public void todayIsTheDayInManilaNotInUtc() {
        // 2026-12-02 17:00 UTC is already 2026-12-03 01:00 in Manila.
        clock.set(Instant.parse("2026-12-02T17:00:00Z"));
        repository.putTask(task("t", "Due on the 2nd", 30, null, LocalDate.of(2026, 12, 2)));
        open();

        assertEquals(DueStatus.OVERDUE, rowOf("t").getStatus());
        assertEquals(LocalDate.of(2026, 12, 3), data().getToday());
    }

    private MaintenanceRow rowOf(String id) {
        for (MaintenanceRow row : data().getRows()) {
            if (row.getTask().getId().equals(id)) {
                return row;
            }
        }
        throw new AssertionError("no row " + id);
    }

    // ---- Mark done ----

    @Test
    public void markDoneMovesTheNextDueDateByTheInterval() {
        MaintenanceTask filter = task("t1", "Filter change", 30, null, TODAY.minusDays(3));
        repository.putTask(filter);
        MaintenanceViewModel viewModel = open();

        viewModel.markDone(filter);

        MaintenanceTask stored = repository.getTask("t1");
        assertEquals(TODAY, stored.getLastDone());
        assertEquals(TODAY.plusDays(30), stored.getNextDue());
        assertEquals(MaintenanceMessage.MARKED_DONE, lastResult.getMessage());
        assertEquals("Filter change", lastResult.getTaskName());
        assertEquals(TODAY.plusDays(30), lastResult.getNextDue());
        assertEquals(DueStatus.OK, rowOf("t1").getStatus());
    }

    @Test
    public void markDoneOfflineShowsAnErrorAndChangesNothing() {
        MaintenanceTask filter = task("t1", "Filter change", 30, null, TODAY.minusDays(3));
        repository.putTask(filter);
        MaintenanceViewModel viewModel = open();
        network.setOnline(false);

        viewModel.markDone(filter);

        assertEquals(MaintenanceMessage.NEEDS_INTERNET, lastResult.getMessage());
        assertEquals(filter, repository.getTask("t1"));
    }

    @Test
    public void aFailedMarkDoneShowsTheError() {
        MaintenanceTask filter = task("t1", "Filter change", 30, null, TODAY);
        repository.putTask(filter);
        MaintenanceViewModel viewModel = open();
        repository.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.markDone(filter);

        assertEquals(MaintenanceMessage.FAILED, lastResult.getMessage());
        assertFalse(viewModel.getSaving().getValue());
    }

    // ---- Add, edit, delete ----

    @Test
    public void addingATaskIsFirstDueOneIntervalFromToday() {
        repository.putTask(task("t1", "Existing", 30, null, TODAY.plusDays(30)));
        MaintenanceViewModel viewModel = open();

        Set<MaintenanceFormError> errors = viewModel.save(null, "  Clean   tank ", " 14 ", "Scrub it");

        assertTrue(errors.isEmpty());
        MaintenanceTask saved = repository.getTask("task1");
        assertEquals("Clean tank", saved.getName());
        assertEquals(14, saved.getIntervalDays());
        assertEquals(TODAY.plusDays(14), saved.getNextDue());
        assertNull(saved.getLastDone());
        assertEquals("Scrub it", saved.getNote());
        assertEquals(MaintenanceMessage.ADDED, lastResult.getMessage());
        assertTrue(sheetClosed);
    }

    @Test
    public void editingTheNameAndNoteKeepsTheDueDate() {
        MaintenanceTask original = task("t1", "Filter", 30, TODAY.minusDays(10), TODAY.plusDays(20));
        repository.putTask(original);
        MaintenanceViewModel viewModel = open();

        viewModel.save("t1", "Filter change", "30", "Use the big one");

        MaintenanceTask stored = repository.getTask("t1");
        assertEquals("Filter change", stored.getName());
        assertEquals(TODAY.plusDays(20), stored.getNextDue());
        assertEquals(TODAY.minusDays(10), stored.getLastDone());
        assertEquals(MaintenanceMessage.SAVED, lastResult.getMessage());
    }

    @Test
    public void changingTheIntervalCountsFromTheLastDoneDay() {
        repository.putTask(task("t1", "Filter", 30, TODAY.minusDays(10), TODAY.plusDays(20)));
        MaintenanceViewModel viewModel = open();

        viewModel.save("t1", "Filter", "14", "");

        assertEquals(TODAY.minusDays(10).plusDays(14), repository.getTask("t1").getNextDue());
    }

    @Test
    public void changingTheIntervalOfANeverDoneTaskCountsFromTheDayItWasCreated() {
        repository.putTask(task("t1", "Filter", 30, null, TODAY.plusDays(30)));
        MaintenanceViewModel viewModel = open();

        viewModel.save("t1", "Filter", "7", "");

        assertEquals(TODAY.plusDays(7), repository.getTask("t1").getNextDue());
    }

    @Test
    public void deletingATaskRemovesItAndClosesTheSheet() {
        repository.putTask(task("t1", "Filter", 30, null, TODAY));
        MaintenanceViewModel viewModel = open();

        viewModel.delete("t1");

        assertNull(repository.getTask("t1"));
        assertEquals(MaintenanceMessage.DELETED, lastResult.getMessage());
        assertTrue(sheetClosed);
    }

    @Test
    public void offlineSavesAndDeletesAreRefused() {
        repository.putTask(task("t1", "Filter", 30, null, TODAY));
        MaintenanceViewModel viewModel = open();
        network.setOnline(false);

        viewModel.save(null, "New", "5", "");
        assertEquals(MaintenanceMessage.NEEDS_INTERNET, lastFailure);
        lastFailure = null;
        viewModel.delete("t1");

        assertEquals(MaintenanceMessage.NEEDS_INTERNET, lastFailure);
        assertNotNull(repository.getTask("t1"));
        assertNull(repository.getTask("task1"));
        assertFalse(sheetClosed);
    }

    // ---- Validation ----

    @Test
    public void theNameIsRequiredAndAtMostSixtyCharacters() {
        MaintenanceViewModel viewModel = open();

        assertEquals(EnumSet.of(MaintenanceFormError.NAME_REQUIRED), viewModel.check("   ", "5", ""));
        assertTrue(viewModel.check("x".repeat(60), "5", "").isEmpty());
        assertEquals(EnumSet.of(MaintenanceFormError.NAME_TOO_LONG), viewModel.check("x".repeat(61), "5", ""));
    }

    @Test
    public void theIntervalMustBeAWholeNumberOfDaysFromOneTo365() {
        MaintenanceViewModel viewModel = open();

        assertEquals(EnumSet.of(MaintenanceFormError.INTERVAL_REQUIRED), viewModel.check("Task", " ", ""));
        assertEquals(EnumSet.of(MaintenanceFormError.INTERVAL_OUT_OF_RANGE), viewModel.check("Task", "0", ""));
        assertEquals(EnumSet.of(MaintenanceFormError.INTERVAL_OUT_OF_RANGE), viewModel.check("Task", "366", ""));
        assertEquals(EnumSet.of(MaintenanceFormError.INTERVAL_OUT_OF_RANGE), viewModel.check("Task", "1.5", ""));
        assertEquals(EnumSet.of(MaintenanceFormError.INTERVAL_OUT_OF_RANGE),
                viewModel.check("Task", "99999999999", ""));
        assertTrue(viewModel.check("Task", "1", "").isEmpty());
        assertTrue(viewModel.check("Task", "365", "").isEmpty());
    }

    @Test
    public void theNoteIsAtMostTwoHundredCharacters() {
        MaintenanceViewModel viewModel = open();

        assertTrue(viewModel.check("Task", "5", "x".repeat(200)).isEmpty());
        assertEquals(EnumSet.of(MaintenanceFormError.NOTE_TOO_LONG), viewModel.check("Task", "5", "x".repeat(201)));
    }

    @Test
    public void aTaskWithProblemsIsNotSaved() {
        MaintenanceViewModel viewModel = open();

        Set<MaintenanceFormError> errors = viewModel.save(null, "", "", "");

        assertEquals(EnumSet.of(MaintenanceFormError.NAME_REQUIRED, MaintenanceFormError.INTERVAL_REQUIRED),
                errors);
        assertEquals(3, data().getRows().size());
    }

    @Test
    public void theFirstDueDateHintFollowsTheTypedInterval() {
        MaintenanceViewModel viewModel = open();

        assertEquals(TODAY.plusDays(10), viewModel.firstDueFor("10"));
        assertNull(viewModel.firstDueFor("abc"));
        assertNull(viewModel.firstDueFor("0"));
    }

    // ---- Discard detection ----

    @Test
    public void anUntouchedAddSheetIsNotDirtyAndTypingMakesItDirty() {
        MaintenanceViewModel viewModel = open();

        assertFalse(viewModel.isDirty(null, "", "", ""));
        assertTrue(viewModel.isDirty(null, "Filter", "", ""));
        assertTrue(viewModel.isDirty(null, "", "30", ""));
        assertTrue(viewModel.isDirty(null, "", "", "note"));
    }

    @Test
    public void anEditSheetIsDirtyOnlyWhenAFieldDiffersFromTheStoredTask() {
        repository.putTask(new MaintenanceTask.Builder().id("t1").name("Filter").intervalDays(30)
                .nextDue(TODAY).note("Big one").createdAt(NOW).updatedAt(NOW).build());
        MaintenanceViewModel viewModel = open();

        assertFalse(viewModel.isDirty("t1", "Filter", "30", "Big one"));
        assertFalse(viewModel.isDirty("t1", "  Filter ", "30", "Big  one"));
        assertTrue(viewModel.isDirty("t1", "Filter 2", "30", "Big one"));
        assertTrue(viewModel.isDirty("t1", "Filter", "31", "Big one"));
        assertTrue(viewModel.isDirty("t1", "Filter", "30", ""));
    }

    /** The fake that counts how often the starting tasks are requested. */
    private static final class CountingRepository extends FakeMaintenanceRepository {
        int seedCalls;

        CountingRepository(@NonNull java.time.Clock clock) {
            super(clock);
        }

        @Override
        public void seedPresetsIfEmpty(@NonNull Callback<Void> callback) {
            seedCalls++;
            super.seedPresetsIfEmpty(callback);
        }
    }
}
