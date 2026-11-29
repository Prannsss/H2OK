package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;
import java.util.function.UnaryOperator;

import javax.inject.Inject;

/**
 * State and actions of the station details screen: live status, name, phone, closed-today
 * override and the weekly hours editor.
 */
@HiltViewModel
public class StationDetailsViewModel extends ViewModel {

    /** Longest accepted station name. */
    public static final int MAX_NAME_LENGTH = 40;

    private static final long MILLIS_PER_MINUTE = 60_000L;

    private final StationRepository repository;
    private final LiveData<Result<StationSettings>> source;
    private final Clock clock;
    private final NetworkStatus networkStatus;
    private final MutableLiveData<UiState<StationSettings>> settingsState =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<StationStatusUi> status = new MutableLiveData<>();
    private final MutableLiveData<Boolean> closedToday = new MutableLiveData<>(false);
    private final MutableLiveData<HoursEditorState> hoursEditor = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<StationMessage>> messages =
            new MutableLiveData<>();
    private final Observer<Result<StationSettings>> settingsObserver = this::onSettings;

    @Nullable
    private StationSettings current;
    private boolean defaultsRequested;
    @Nullable
    private DayOfWeek pendingDay;
    @Nullable
    private HoursField pendingField;

    /**
     * Creates the view model and starts observing the station settings.
     *
     * @param repository the station settings store
     * @param clock the clock that tells the current time
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public StationDetailsViewModel(@NonNull StationRepository repository, @NonNull Clock clock,
            @NonNull NetworkStatus networkStatus) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.source = repository.observeSettings();
        source.observeForever(settingsObserver);
    }

    @Override
    protected void onCleared() {
        source.removeObserver(settingsObserver);
    }

    /** Returns the loading, error or loaded settings. */
    @NonNull
    public LiveData<UiState<StationSettings>> getSettingsState() {
        return settingsState;
    }

    /** Returns the live status, from the saved settings and the clock. */
    @NonNull
    public LiveData<StationStatusUi> getStatus() {
        return status;
    }

    /** Returns true when the station is marked closed for today. */
    @NonNull
    public LiveData<Boolean> getClosedToday() {
        return closedToday;
    }

    /** Returns the weekly hours editor state; null until the settings load. */
    @NonNull
    public LiveData<HoursEditorState> getHoursEditor() {
        return hoursEditor;
    }

    /** Returns one-shot messages for a Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<StationMessage>> getMessages() {
        return messages;
    }

    /** Re-evaluates the live status, for example once a minute. */
    public void refreshStatus() {
        if (current != null) {
            publishDerivedState(current);
        }
    }

    /** Returns how long until the clock shows the next whole minute. */
    public long millisUntilNextMinute() {
        return MILLIS_PER_MINUTE - Math.floorMod(clock.millis(), MILLIS_PER_MINUTE);
    }

    /** Tries loading again after an error. */
    public void retry() {
        settingsState.setValue(UiState.loading(null));
        repository.ensureDefaults(result -> {
            if (!result.isSuccess()) {
                settingsState.setValue(UiState.error(result.getError(), null));
            }
        });
    }

    /**
     * Validates and saves a new station name.
     *
     * @param raw the typed name
     * @return null when accepted, otherwise why it was rejected
     */
    @Nullable
    public InputError submitName(@NonNull String raw) {
        String name = Objects.requireNonNull(raw, "raw").trim();
        if (name.isEmpty()) {
            return InputError.NAME_EMPTY;
        }
        if (name.length() > MAX_NAME_LENGTH) {
            return InputError.NAME_TOO_LONG;
        }
        StationSettings settings = requireSettings();
        if (!name.equals(settings.getName())) {
            save(settings.toBuilder().name(name).build(), StationMessage.NAME_SAVED);
        }
        return null;
    }

    /**
     * Validates and saves a new contact number.
     *
     * @param raw the typed number, in any common format
     * @return null when accepted, otherwise why it was rejected
     */
    @Nullable
    public InputError submitPhone(@NonNull String raw) {
        if (!PhoneNumber.isValid(raw)) {
            return InputError.PHONE_INVALID;
        }
        PhoneNumber phone = PhoneNumber.parse(raw);
        StationSettings settings = requireSettings();
        if (!phone.equals(settings.getPhone())) {
            save(settings.toBuilder().phone(phone).build(), StationMessage.PHONE_SAVED);
        }
        return null;
    }

    /**
     * Marks the station closed for the rest of today, or removes that mark.
     *
     * @param closed true to close for today
     */
    public void setClosedToday(boolean closed) {
        StationSettings settings = requireSettings();
        StationSettings.Builder builder = settings.toBuilder();
        if (closed) {
            builder.openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                    .overrideDate(today());
        } else {
            builder.openOverride(StationSettings.OpenOverride.NONE).overrideDate(null);
        }
        save(builder.build(), closed ? StationMessage.CLOSED_TODAY_ON
                : StationMessage.CLOSED_TODAY_OFF);
    }

    /**
     * Opens or closes a weekday in the editor.
     *
     * @param day the weekday
     * @param open true to open it
     */
    public void setDayOpen(@NonNull DayOfWeek day, boolean open) {
        editDay(day, draft -> draft.withOpen(open));
    }

    /**
     * Remembers which time the owner is picking, so the answer still reaches the right field if
     * the screen is recreated (for example by a rotation) while the picker is open.
     *
     * @param day the weekday being edited
     * @param field which time of that day
     */
    public void requestTimeEdit(@NonNull DayOfWeek day, @NonNull HoursField field) {
        pendingDay = Objects.requireNonNull(day, "day");
        pendingField = Objects.requireNonNull(field, "field");
    }

    /**
     * Applies a picked time to the time requested with {@link #requestTimeEdit}. Ignored when no
     * request is pending, so a stale picker cannot change anything.
     *
     * @param time the picked time
     */
    public void applyPickedTime(@NonNull LocalTime time) {
        Objects.requireNonNull(time, "time");
        DayOfWeek day = pendingDay;
        HoursField field = pendingField;
        pendingDay = null;
        pendingField = null;
        if (day != null && field != null) {
            setTime(day, field, time);
        }
    }

    /**
     * Changes one time of a weekday in the editor.
     *
     * @param day the weekday
     * @param field which time
     * @param time the new time
     */
    public void setTime(@NonNull DayOfWeek day, @NonNull HoursField field,
            @NonNull LocalTime time) {
        editDay(day, draft -> draft.withTime(field, time));
    }

    /**
     * Switches the break of a weekday on or off in the editor.
     *
     * @param day the weekday
     * @param enabled true to give the day a break
     */
    public void setBreakEnabled(@NonNull DayOfWeek day, boolean enabled) {
        editDay(day, draft -> draft.withBreakEnabled(enabled));
    }

    /** Saves the edited weekly hours when they are valid and changed. */
    public void saveHours() {
        HoursEditorState editor = hoursEditor.getValue();
        if (editor == null || !editor.canSave()) {
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(StationMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        StationSettings settings = requireSettings();
        hoursEditor.setValue(new HoursEditorState(editor.getDraft(), true, true));
        StationSettings updated = settings.toBuilder()
                .hours(editor.getDraft().toWeeklyHours()).build();
        repository.save(updated, result -> {
            if (result.isSuccess()) {
                apply(updated);
                hoursEditor.setValue(new HoursEditorState(editor.getDraft(), false, false));
                messages.setValue(new ConsumableEvent<>(StationMessage.HOURS_SAVED));
            } else {
                hoursEditor.setValue(new HoursEditorState(editor.getDraft(), true, false));
                messages.setValue(new ConsumableEvent<>(errorMessage(result.getError())));
            }
        });
    }

    private void editDay(DayOfWeek day, UnaryOperator<DayHoursDraft> change) {
        HoursEditorState editor = hoursEditor.getValue();
        if (editor == null || editor.isSaving()) {
            return;
        }
        WeeklyHoursDraft draft = editor.getDraft().with(change.apply(editor.getDraft().get(day)));
        hoursEditor.setValue(new HoursEditorState(draft,
                !draft.matches(requireSettings().getHours()), false));
    }

    private void save(StationSettings updated, StationMessage success) {
        if (!networkStatus.isOnline()) {
            // Put the last saved values back on screen and say why nothing happened.
            settingsState.setValue(UiState.success(requireSettings()));
            publishDerivedState(requireSettings());
            messages.setValue(new ConsumableEvent<>(StationMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        repository.save(updated, result -> {
            if (result.isSuccess()) {
                apply(updated);
                messages.setValue(new ConsumableEvent<>(success));
            } else {
                settingsState.setValue(UiState.success(requireSettings()));
                publishDerivedState(requireSettings());
                messages.setValue(new ConsumableEvent<>(errorMessage(result.getError())));
            }
        });
    }

    private void onSettings(Result<StationSettings> result) {
        if (result.isSuccess()) {
            apply(Objects.requireNonNull(result.getValue(), "settings"));
            return;
        }
        AppError error = result.getError();
        if (error.getKind() == AppError.Kind.NOT_FOUND && !defaultsRequested) {
            defaultsRequested = true;
            retry();
            return;
        }
        settingsState.setValue(UiState.error(error, current));
    }

    private void apply(StationSettings settings) {
        current = settings;
        settingsState.setValue(UiState.success(settings));
        publishDerivedState(settings);
        HoursEditorState editor = hoursEditor.getValue();
        if (editor == null || !editor.isDirty()) {
            hoursEditor.setValue(new HoursEditorState(
                    WeeklyHoursDraft.from(settings.getHours()), false, false));
        } else {
            hoursEditor.setValue(new HoursEditorState(editor.getDraft(),
                    !editor.getDraft().matches(settings.getHours()), editor.isSaving()));
        }
    }

    private void publishDerivedState(StationSettings settings) {
        LocalDateTime now = LocalDateTime.now(clock);
        status.setValue(StationStatusCalculator.evaluate(settings, now));
        closedToday.setValue(settings.getOpenOverride() == StationSettings.OpenOverride.CLOSED_TODAY
                && now.toLocalDate().equals(settings.getOverrideDate()));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    @NonNull
    private StationSettings requireSettings() {
        if (current == null) {
            throw new IllegalStateException("Station settings are not loaded yet");
        }
        return current;
    }

    private static StationMessage errorMessage(AppError error) {
        return error.getKind() == AppError.Kind.NETWORK
                ? StationMessage.ERROR_NEEDS_INTERNET : StationMessage.ERROR_GENERIC;
    }
}
