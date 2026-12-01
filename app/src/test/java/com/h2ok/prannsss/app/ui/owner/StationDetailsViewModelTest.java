package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

public class StationDetailsViewModelTest {

    private static final ZoneId ZONE = ZoneOffset.UTC;
    /** A Wednesday, 10:00:20. */
    private static final Instant WEDNESDAY = Instant.parse("2026-12-02T10:00:20Z");
    /** A Saturday, 10:00:00. */
    private static final Instant SATURDAY = Instant.parse("2026-12-05T10:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeStationRepository repository;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
    }

    private StationDetailsViewModel viewModel(Instant now) {
        return new StationDetailsViewModel(repository, Clock.fixed(now, ZONE), network);
    }

    private StationSettings saved() {
        return repository.observeSettings().getValue().getValue();
    }

    @Test
    public void loadsSettingsAndStatus() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        UiState<StationSettings> state = vm.getSettingsState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals("H2OK", state.getData().getName());
        assertEquals(StationStatusUi.State.OPEN, vm.getStatus().getValue().getState());
        assertFalse(vm.getClosedToday().getValue());
        HoursEditorState editor = vm.getHoursEditor().getValue();
        assertFalse(editor.isDirty());
        assertFalse(editor.canSave());
        assertTrue(editor.getDraft().get(DayOfWeek.MONDAY).isOpen());
        assertFalse(editor.getDraft().get(DayOfWeek.SATURDAY).isOpen());
    }

    @Test
    public void missingSettingsDocumentIsSeededWithDefaults() {
        repository = new FakeStationRepository();

        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertEquals(1, repository.getEnsureDefaultsCount());
        assertEquals(UiState.Status.SUCCESS, vm.getSettingsState().getValue().getStatus());
        assertEquals(StationSettings.defaults(), vm.getSettingsState().getValue().getData());
    }

    @Test
    public void seedingFailureShowsErrorAndRetryRecovers() {
        repository = new FakeStationRepository();
        repository.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));

        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertEquals(UiState.Status.ERROR, vm.getSettingsState().getValue().getStatus());
        assertEquals(AppError.Kind.NETWORK, vm.getSettingsState().getValue().getError().getKind());

        repository.setFailure(null);
        vm.retry();
        assertEquals(UiState.Status.SUCCESS, vm.getSettingsState().getValue().getStatus());
    }

    @Test
    public void validNameIsSavedAndTrimmed() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertNull(vm.submitName("  Aqua Pura  "));

        assertEquals("Aqua Pura", saved().getName());
        assertEquals(StationMessage.NAME_SAVED, vm.getMessages().getValue().peek());
    }

    @Test
    public void invalidNamesAreRejectedWithoutSaving() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertEquals(InputError.NAME_EMPTY, vm.submitName("   "));
        assertEquals(InputError.NAME_TOO_LONG,
                vm.submitName("x".repeat(StationDetailsViewModel.MAX_NAME_LENGTH + 1)));

        assertEquals("H2OK", saved().getName());
        assertNull(vm.getMessages().getValue());
    }

    @Test
    public void validPhoneIsSavedInAnyFormat() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertNull(vm.submitPhone("0917 123 4567"));

        assertEquals(PhoneNumber.parse("+639171234567"), saved().getPhone());
        assertEquals(StationMessage.PHONE_SAVED, vm.getMessages().getValue().peek());
    }

    @Test
    public void invalidPhoneIsRejectedWithoutSaving() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertEquals(InputError.PHONE_INVALID, vm.submitPhone("12345"));
        assertEquals(InputError.PHONE_INVALID, vm.submitPhone(""));

        assertEquals(PhoneNumber.parse("+639953952134"), saved().getPhone());
        assertNull(vm.getMessages().getValue());
    }

    @Test
    public void closingADayMakesTheEditorDirtyAndSavesIt() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.setDayOpen(DayOfWeek.TUESDAY, false);
        assertTrue(vm.getHoursEditor().getValue().isDirty());
        assertTrue(vm.getHoursEditor().getValue().canSave());

        vm.saveHours();

        assertFalse(saved().getHours().get(DayOfWeek.TUESDAY).isOpen());
        assertFalse(vm.getHoursEditor().getValue().isDirty());
        assertFalse(vm.getHoursEditor().getValue().isSaving());
        assertEquals(StationMessage.HOURS_SAVED, vm.getMessages().getValue().peek());
    }

    @Test
    public void reopeningADayRestoresItsEarlierTimes() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.setDayOpen(DayOfWeek.TUESDAY, false);
        vm.setDayOpen(DayOfWeek.TUESDAY, true);

        assertFalse(vm.getHoursEditor().getValue().isDirty());
        assertEquals(DayHours.of(LocalTime.of(8, 0), LocalTime.of(17, 0))
                        .withBreak(LocalTime.of(12, 0), LocalTime.of(13, 0)),
                vm.getHoursEditor().getValue().getDraft().get(DayOfWeek.TUESDAY).toDayHours());
    }

    @Test
    public void openingSaturdayUpdatesTheLiveStatus() {
        StationDetailsViewModel vm = viewModel(SATURDAY);
        assertEquals(StationStatusUi.State.CLOSED, vm.getStatus().getValue().getState());

        vm.setDayOpen(DayOfWeek.SATURDAY, true);
        vm.setTime(DayOfWeek.SATURDAY, HoursField.CLOSE, LocalTime.of(12, 0));
        vm.setBreakEnabled(DayOfWeek.SATURDAY, false);
        // Editing alone does not change the live status; saving does.
        assertEquals(StationStatusUi.State.CLOSED, vm.getStatus().getValue().getState());
        vm.saveHours();

        StationStatusUi status = vm.getStatus().getValue();
        assertEquals(StationStatusUi.State.OPEN, status.getState());
        assertEquals(StationStatusUi.Change.CLOSES, status.getChange());
        assertEquals(LocalTime.of(12, 0), status.getChangeTime());
        assertEquals(DayHours.of(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                saved().getHours().get(DayOfWeek.SATURDAY));
    }

    @Test
    public void closeNotAfterOpenIsAnInlineErrorAndCannotBeSaved() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.setTime(DayOfWeek.MONDAY, HoursField.CLOSE, LocalTime.of(7, 0));

        HoursEditorState editor = vm.getHoursEditor().getValue();
        assertEquals(DayError.CLOSE_NOT_AFTER_OPEN, editor.errorFor(DayOfWeek.MONDAY));
        assertNull(editor.errorFor(DayOfWeek.TUESDAY));
        assertFalse(editor.canSave());
        vm.saveHours();
        assertNull(vm.getMessages().getValue());
        assertEquals(LocalTime.of(17, 0),
                saved().getHours().get(DayOfWeek.MONDAY).getHours().getEnd());
    }

    @Test
    public void breakOutsideOpeningHoursIsAnError() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.setTime(DayOfWeek.MONDAY, HoursField.BREAK_START, LocalTime.of(7, 0));

        assertEquals(DayError.BREAK_OUTSIDE_HOURS,
                vm.getHoursEditor().getValue().errorFor(DayOfWeek.MONDAY));
        assertFalse(vm.getHoursEditor().getValue().canSave());

        vm.setTime(DayOfWeek.MONDAY, HoursField.BREAK_START, LocalTime.of(12, 0));
        vm.setTime(DayOfWeek.MONDAY, HoursField.BREAK_END, LocalTime.of(18, 0));
        assertEquals(DayError.BREAK_OUTSIDE_HOURS,
                vm.getHoursEditor().getValue().errorFor(DayOfWeek.MONDAY));
    }

    @Test
    public void breakEndingBeforeItStartsIsAnError() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.setTime(DayOfWeek.MONDAY, HoursField.BREAK_END, LocalTime.of(11, 0));

        assertEquals(DayError.BREAK_END_NOT_AFTER_START,
                vm.getHoursEditor().getValue().errorFor(DayOfWeek.MONDAY));
    }

    @Test
    public void breakCanBeRemovedAndErrorsOnClosedDaysAreIgnored() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);
        vm.setTime(DayOfWeek.MONDAY, HoursField.BREAK_END, LocalTime.of(11, 0));

        vm.setBreakEnabled(DayOfWeek.MONDAY, false);

        assertNull(vm.getHoursEditor().getValue().errorFor(DayOfWeek.MONDAY));
        assertTrue(vm.getHoursEditor().getValue().canSave());
        vm.setTime(DayOfWeek.MONDAY, HoursField.CLOSE, LocalTime.of(7, 0));
        vm.setDayOpen(DayOfWeek.MONDAY, false);
        assertNull(vm.getHoursEditor().getValue().errorFor(DayOfWeek.MONDAY));
    }

    @Test
    public void closedTodaySetsTodaysOverrideAndStatus() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.setClosedToday(true);

        assertEquals(StationSettings.OpenOverride.CLOSED_TODAY, saved().getOpenOverride());
        assertEquals(LocalDate.of(2026, 12, 2), saved().getOverrideDate());
        assertTrue(vm.getClosedToday().getValue());
        StationStatusUi status = vm.getStatus().getValue();
        assertEquals(StationStatusUi.State.CLOSED_TODAY, status.getState());
        assertEquals(StationStatusUi.Change.OPENS, status.getChange());
        assertEquals(1, status.getDaysAhead());
        assertEquals(StationMessage.CLOSED_TODAY_ON, vm.getMessages().getValue().peek());

        vm.setClosedToday(false);

        assertEquals(StationSettings.OpenOverride.NONE, saved().getOpenOverride());
        assertNull(saved().getOverrideDate());
        assertFalse(vm.getClosedToday().getValue());
        assertEquals(StationStatusUi.State.OPEN, vm.getStatus().getValue().getState());
    }

    @Test
    public void staleOverrideFromAnotherDayIsNotShownAsClosedToday() {
        repository.setSettings(StationSettings.builder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(LocalDate.of(2026, 12, 1)).build());

        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertFalse(vm.getClosedToday().getValue());
        assertEquals(StationStatusUi.State.OPEN, vm.getStatus().getValue().getState());
    }

    @Test
    public void saveFailureOfflineReportsNeedsInternetAndKeepsTheDraft() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);
        vm.setDayOpen(DayOfWeek.TUESDAY, false);
        repository.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));

        vm.saveHours();

        assertEquals(StationMessage.ERROR_NEEDS_INTERNET, vm.getMessages().getValue().peek());
        HoursEditorState editor = vm.getHoursEditor().getValue();
        assertTrue(editor.isDirty());
        assertFalse(editor.isSaving());
        assertTrue(editor.canSave());
        assertTrue(saved().getHours().get(DayOfWeek.TUESDAY).isOpen());
    }

    @Test
    public void otherSaveFailuresReportAGenericError() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);
        repository.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "denied"));

        vm.setClosedToday(true);

        assertEquals(StationMessage.ERROR_GENERIC, vm.getMessages().getValue().peek());
        assertFalse(vm.getClosedToday().getValue());
    }

    @Test
    public void offlineSaveHoursShowsNeedsInternetWithoutSavingOrFreezingTheEditor() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);
        vm.setDayOpen(DayOfWeek.TUESDAY, false);
        network.setOnline(false);

        vm.saveHours();

        assertEquals(StationMessage.ERROR_NEEDS_INTERNET, vm.getMessages().getValue().peek());
        HoursEditorState editor = vm.getHoursEditor().getValue();
        assertTrue(editor.isDirty());
        assertFalse(editor.isSaving());
        assertTrue(saved().getHours().get(DayOfWeek.TUESDAY).isOpen());
    }

    @Test
    public void offlineNamePhoneAndClosedTodayAreNotSaved() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);
        network.setOnline(false);

        assertNull(vm.submitName("Aqua Pura"));
        assertEquals(StationMessage.ERROR_NEEDS_INTERNET, vm.getMessages().getValue().peek());
        assertEquals("H2OK", saved().getName());

        assertNull(vm.submitPhone("0917 123 4567"));
        assertEquals(PhoneNumber.parse("+639953952134"), saved().getPhone());

        vm.setClosedToday(true);
        assertFalse(vm.getClosedToday().getValue());
        assertEquals(StationSettings.OpenOverride.NONE, saved().getOpenOverride());
        assertEquals("H2OK", vm.getSettingsState().getValue().getData().getName());
    }

    @Test
    public void invalidInputIsReportedInlineEvenWhenOffline() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);
        network.setOnline(false);

        assertEquals(InputError.NAME_EMPTY, vm.submitName(" "));
        assertNull(vm.getMessages().getValue());
    }

    @Test
    public void pickedTimeGoesToTheRequestedFieldEvenIfTheScreenWasRecreated() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.requestTimeEdit(DayOfWeek.MONDAY, HoursField.CLOSE);
        // The fragment is recreated here; the view model (and its pending request) survives.
        vm.applyPickedTime(LocalTime.of(18, 30));

        assertEquals(LocalTime.of(18, 30), vm.getHoursEditor().getValue().getDraft()
                .get(DayOfWeek.MONDAY).toDayHours().getHours().getEnd());
        assertTrue(vm.getHoursEditor().getValue().isDirty());
    }

    @Test
    public void pickedTimeWithoutARequestIsIgnoredAndRequestsAreSingleUse() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        vm.applyPickedTime(LocalTime.of(18, 30));
        assertFalse(vm.getHoursEditor().getValue().isDirty());

        vm.requestTimeEdit(DayOfWeek.MONDAY, HoursField.CLOSE);
        vm.applyPickedTime(LocalTime.of(18, 30));
        vm.applyPickedTime(LocalTime.of(19, 0));
        assertEquals(LocalTime.of(18, 30), vm.getHoursEditor().getValue().getDraft()
                .get(DayOfWeek.MONDAY).toDayHours().getHours().getEnd());
    }

    @Test
    public void refreshStatusFollowsTheClock() {
        // 11:59:59 on Wednesday, then the clock moves to 12:00:00 (the break starts).
        repository.setSettings(StationSettings.defaults());
        MutableClock clock = new MutableClock(Instant.parse("2026-12-02T11:59:59Z"));
        StationDetailsViewModel vm = new StationDetailsViewModel(repository, clock, network);
        assertEquals(StationStatusUi.State.OPEN, vm.getStatus().getValue().getState());

        clock.set(Instant.parse("2026-12-02T12:00:00Z"));
        vm.refreshStatus();

        assertEquals(StationStatusUi.State.ON_BREAK, vm.getStatus().getValue().getState());
    }

    @Test
    public void millisUntilNextMinuteCountsToTheMinuteBoundary() {
        assertEquals(40_000L, viewModel(WEDNESDAY).millisUntilNextMinute());
        assertEquals(60_000L, viewModel(SATURDAY).millisUntilNextMinute());
    }

    @Test(expected = IllegalStateException.class)
    public void actionsBeforeSettingsLoadFailLoudly() {
        repository = new FakeStationRepository();
        repository.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        viewModel(WEDNESDAY).submitName("Name");
    }

    /** A clock whose time the test can move. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void set(Instant value) {
            this.now = value;
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    public void stationNameSpacingIsCleanedButCaseIsKept() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertNull(vm.submitName("  aqua   pura \n refill  "));

        assertEquals("aqua pura refill", saved().getName());
    }

    @Test
    public void stationPhoneIsSavedAsE164FromAnySpacing() {
        StationDetailsViewModel vm = viewModel(WEDNESDAY);

        assertNull(vm.submitPhone("+63  917 123 4567"));
        assertEquals("+639171234567", saved().getPhone().e164());

        assertNull(vm.submitPhone("09181112222"));
        assertEquals("+639181112222", saved().getPhone().e164());
    }
}
