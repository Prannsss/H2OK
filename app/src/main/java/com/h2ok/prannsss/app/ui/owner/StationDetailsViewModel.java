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
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.SlotHoursCheck;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

import javax.inject.Inject;

/**
 * State and actions of the station details screen: live status, name, phone, closed-today
 * override, the weekly hours editor and the delivery slots editor.
 */
@HiltViewModel
public class StationDetailsViewModel extends ViewModel {

    /** Longest accepted station name. */
    public static final int MAX_NAME_LENGTH = 40;

    private static final int NO_SLOT = -1;
    private static final long MILLIS_PER_MINUTE = 60_000L;
    private static final LocalTime FIRST_SLOT_START = LocalTime.of(8, 0);
    private static final long NEW_SLOT_HOURS = 2L;
    /** A new slot starting after this time would not fit before midnight. */
    private static final LocalTime LAST_NEW_SLOT_START = LocalTime.of(21, 59);

    private final StationRepository repository;
    private final LiveData<Result<StationSettings>> source;
    private final Clock clock;
    private final NetworkStatus networkStatus;
    private final MutableLiveData<UiState<StationSettings>> settingsState =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<StationStatusUi> status = new MutableLiveData<>();
    private final MutableLiveData<Boolean> closedToday = new MutableLiveData<>(false);
    private final MutableLiveData<HoursEditorState> hoursEditor = new MutableLiveData<>();
    private final MutableLiveData<SlotsEditorState> slotsEditor = new MutableLiveData<>();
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
    private int pendingSlotIndex = NO_SLOT;
    @Nullable
    private SlotField pendingSlotField;
    private boolean pendingReminder;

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

    /** Returns the delivery slots editor state; null until the settings load. */
    @NonNull
    public LiveData<SlotsEditorState> getSlotsEditor() {
        return slotsEditor;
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
        String name = TextNormalizer.singleLine(Objects.requireNonNull(raw, "raw"));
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
        PhoneNumber phone = PhoneNumber.parseFlexible(Objects.requireNonNull(raw, "raw"));
        if (phone == null) {
            return InputError.PHONE_INVALID;
        }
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
        pendingSlotIndex = NO_SLOT;
        pendingSlotField = null;
        pendingReminder = false;
    }

    /**
     * Remembers that the owner is picking the reminder time, like {@link #requestTimeEdit} does for
     * the weekly hours.
     */
    public void requestReminderTimeEdit() {
        pendingReminder = true;
        pendingDay = null;
        pendingField = null;
        pendingSlotIndex = NO_SLOT;
        pendingSlotField = null;
    }

    /**
     * Remembers which end of which delivery slot the owner is picking, like
     * {@link #requestTimeEdit} does for the weekly hours.
     *
     * @param index the position of the slot in the editor
     * @param field which end of the slot
     */
    public void requestSlotTimeEdit(int index, @NonNull SlotField field) {
        pendingSlotIndex = index;
        pendingSlotField = Objects.requireNonNull(field, "field");
        pendingDay = null;
        pendingField = null;
        pendingReminder = false;
    }

    /**
     * Applies a picked time to the time requested with {@link #requestTimeEdit} or
     * {@link #requestSlotTimeEdit}. Ignored when no request is pending, so a stale picker cannot
     * change anything.
     *
     * @param time the picked time
     */
    public void applyPickedTime(@NonNull LocalTime time) {
        Objects.requireNonNull(time, "time");
        DayOfWeek day = pendingDay;
        HoursField field = pendingField;
        int slotIndex = pendingSlotIndex;
        SlotField slotField = pendingSlotField;
        boolean reminder = pendingReminder;
        pendingReminder = false;
        pendingDay = null;
        pendingField = null;
        pendingSlotIndex = NO_SLOT;
        pendingSlotField = null;
        if (day != null && field != null) {
            setTime(day, field, time);
        } else if (slotIndex != NO_SLOT && slotField != null) {
            setSlotTime(slotIndex, slotField, time);
        } else if (reminder) {
            setReminderTime(time);
        }
    }

    /**
     * Saves the time of the evening-before reminder that buyers with a schedule get. Nothing is
     * sent when the time did not change.
     *
     * @param time the new reminder time
     */
    public void setReminderTime(@NonNull LocalTime time) {
        Objects.requireNonNull(time, "time");
        StationSettings settings = requireSettings();
        if (!time.equals(settings.getReminderTime())) {
            save(settings.toBuilder().reminderTime(time).build(), StationMessage.REMINDER_SAVED);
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

    /**
     * Adds a delivery slot of two hours after the last one (8:00 to 10:00 when there is none).
     * Refused with a message when there is no room left in the day.
     */
    public void addSlot() {
        SlotsEditorState editor = slotsEditor.getValue();
        if (editor == null || editor.isSaving()) {
            return;
        }
        List<DeliverySlot> slots = editor.getSlots();
        LocalTime start = slots.isEmpty() ? FIRST_SLOT_START
                : slots.get(slots.size() - 1).getRange().getEnd();
        if (start.isAfter(LAST_NEW_SLOT_START)) {
            messages.setValue(new ConsumableEvent<>(StationMessage.SLOT_NO_ROOM));
            return;
        }
        List<DeliverySlot> edited = new ArrayList<>(slots);
        edited.add(DeliverySlot.of(start, start.plusHours(NEW_SLOT_HOURS)));
        publishSlots(edited);
    }

    /**
     * Changes one end of a delivery slot. Refused with a message, leaving the slots as they were,
     * when the end is not after the start or the window would overlap another one.
     *
     * @param index the position of the slot in the editor
     * @param field which end
     * @param time the new time
     */
    public void setSlotTime(int index, @NonNull SlotField field, @NonNull LocalTime time) {
        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(time, "time");
        SlotsEditorState editor = slotsEditor.getValue();
        if (editor == null || editor.isSaving() || index < 0 || index >= editor.getSlots().size()) {
            return;
        }
        DeliverySlot old = editor.getSlots().get(index);
        LocalTime start = field == SlotField.START ? time : old.getRange().getStart();
        LocalTime end = field == SlotField.END ? time : old.getRange().getEnd();
        if (!end.isAfter(start)) {
            messages.setValue(new ConsumableEvent<>(StationMessage.SLOT_END_BEFORE_START));
            return;
        }
        List<DeliverySlot> edited = new ArrayList<>(editor.getSlots());
        edited.set(index, DeliverySlot.of(start, end));
        publishSlots(edited);
    }

    /**
     * Removes a delivery slot from the edited list. The screen asks the owner to confirm first;
     * nothing is saved until {@link #saveSlots()}.
     *
     * @param index the position of the slot in the editor
     */
    public void deleteSlot(int index) {
        SlotsEditorState editor = slotsEditor.getValue();
        if (editor == null || editor.isSaving() || index < 0 || index >= editor.getSlots().size()) {
            return;
        }
        List<DeliverySlot> edited = new ArrayList<>(editor.getSlots());
        edited.remove(index);
        publishSlots(edited);
    }

    /** Saves the edited delivery slots when they are changed and the device is online. */
    public void saveSlots() {
        SlotsEditorState editor = slotsEditor.getValue();
        if (editor == null || !editor.canSave()) {
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(StationMessage.ERROR_NEEDS_INTERNET));
            return;
        }
        List<DeliverySlot> slots = editor.getSlots();
        slotsEditor.setValue(slotsState(slots, true, true));
        repository.saveSlots(slots, result -> {
            if (result.isSuccess()) {
                slotsEditor.setValue(slotsState(slots, false, false));
                messages.setValue(new ConsumableEvent<>(StationMessage.SLOTS_SAVED));
            } else {
                slotsEditor.setValue(slotsState(slots, true, false));
                messages.setValue(new ConsumableEvent<>(errorMessage(result.getError())));
            }
        });
    }

    private void publishSlots(List<DeliverySlot> edited) {
        List<DeliverySlot> normalized;
        try {
            normalized = SlotRules.normalize(edited);
        } catch (IllegalArgumentException e) {
            messages.setValue(new ConsumableEvent<>(StationMessage.SLOT_OVERLAP));
            return;
        }
        slotsEditor.setValue(slotsState(normalized,
                !normalized.equals(requireSettings().getSlots()), false));
    }

    private SlotsEditorState slotsState(List<DeliverySlot> slots, boolean dirty, boolean saving) {
        StationSettings settings = requireSettings();
        Set<DeliverySlot> outside = new HashSet<>();
        for (DeliverySlot slot : slots) {
            if (!SlotHoursCheck.fitsSomeOpenDay(settings, slot)) {
                outside.add(slot);
            }
        }
        return new SlotsEditorState(slots, outside, dirty, saving);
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
        SlotsEditorState slots = slotsEditor.getValue();
        if (slots == null || !slots.isDirty()) {
            slotsEditor.setValue(slotsState(settings.getSlots(), false, false));
        } else {
            slotsEditor.setValue(slotsState(slots.getSlots(),
                    !slots.getSlots().equals(settings.getSlots()), slots.isSaving()));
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
