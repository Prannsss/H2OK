package com.h2ok.prannsss.app.ui.owner.maintenance;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.DirtyTracker;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.common.PausableSource;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State of the Maintenance screen and its add or edit sheet: the tasks by next due date with their
 * status, the starting tasks created on first open, mark done, and the saves and deletes. Every
 * write needs the internet.
 */
@HiltViewModel
public class MaintenanceViewModel extends ViewModel implements ScreenVisibility {

    private final MaintenanceRepository maintenance;
    private final NetworkStatus networkStatus;
    private final Clock clock;
    private final MutableLiveData<UiState<MaintenanceContent>> state =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<Boolean> seedFailed = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<MaintenanceResult>> results = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<MaintenanceResult>> closeSheet = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<MaintenanceMessage>> failures = new MutableLiveData<>();
    private final PausableSource<Result<List<MaintenanceTask>>> subscription =
            new PausableSource<>(this::onTasks);

    @Nullable
    private List<MaintenanceTask> latest;

    /**
     * Creates the view model, starts showing the tasks and asks for the starting tasks to be created
     * when there are none.
     *
     * @param maintenance the task store
     * @param networkStatus tells whether a write can complete
     * @param clock tells today
     */
    @Inject
    public MaintenanceViewModel(@NonNull MaintenanceRepository maintenance, @NonNull NetworkStatus networkStatus,
            @NonNull Clock clock) {
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.clock = Objects.requireNonNull(clock, "clock");
        attach();
        seedPresets();
    }

    @Override
    protected void onCleared() {
        subscription.detach();
    }

    @Override
    public void onScreenShown() {
        subscription.resume();
    }

    @Override
    public void onScreenHidden() {
        subscription.pause();
    }

    /**
     * Returns the loading, failed or loaded list.
     *
     * @return the state
     */
    @NonNull
    public LiveData<UiState<MaintenanceContent>> getState() {
        return state;
    }

    /**
     * Tells whether creating the starting tasks failed; the list stays usable.
     *
     * @return true while a Try again is offered
     */
    @NonNull
    public LiveData<Boolean> getSeedFailed() {
        return seedFailed;
    }

    /**
     * Returns true while a task is being saved, deleted or marked done.
     *
     * @return the flag
     */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /**
     * Returns one-shot results the screen shows as a message.
     *
     * @return the events
     */
    @NonNull
    public LiveData<ConsumableEvent<MaintenanceResult>> getResults() {
        return results;
    }

    /**
     * Emits once after a sheet's save or delete worked, so the sheet can close.
     *
     * @return the events
     */
    @NonNull
    public LiveData<ConsumableEvent<MaintenanceResult>> getCloseSheet() {
        return closeSheet;
    }

    /**
     * Returns one-shot failures to show inside the sheet.
     *
     * @return the events
     */
    @NonNull
    public LiveData<ConsumableEvent<MaintenanceMessage>> getFailures() {
        return failures;
    }

    /** Clears results left over from an earlier sheet; the sheet calls it when it opens. */
    public void sheetOpened() {
        closeSheet.setValue(null);
        failures.setValue(null);
    }

    /** Starts listening again after a failure. */
    public void retry() {
        subscription.detach();
        state.setValue(UiState.loading(null));
        attach();
    }

    /** Tries again to create the starting tasks. */
    public void retrySeed() {
        seedPresets();
    }

    /**
     * Returns today in Manila.
     *
     * @return the date
     */
    @NonNull
    public LocalDate today() {
        return clock.instant().atZone(ReportRange.ZONE).toLocalDate();
    }

    /**
     * Finds a task of the list.
     *
     * @param id the task id, required
     * @return the task, or null when it is not in the list (any more)
     */
    @Nullable
    public MaintenanceTask findTask(@NonNull String id) {
        Objects.requireNonNull(id, "id");
        if (latest != null) {
            for (MaintenanceTask task : latest) {
                if (task.getId().equals(id)) {
                    return task;
                }
            }
        }
        return null;
    }

    /**
     * Marks a task done today; the caller has asked "Are you sure?" already. The next due date moves
     * by the task's interval from today.
     *
     * @param task the task, required
     */
    public void markDone(@NonNull MaintenanceTask task) {
        Objects.requireNonNull(task, "task");
        if (!networkStatus.isOnline()) {
            results.setValue(new ConsumableEvent<>(new MaintenanceResult(MaintenanceMessage.NEEDS_INTERNET,
                    task.getName(), null)));
            return;
        }
        saving.setValue(true);
        maintenance.markDone(task, today(), result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                MaintenanceTask done = result.getValue();
                results.setValue(new ConsumableEvent<>(new MaintenanceResult(MaintenanceMessage.MARKED_DONE,
                        done.getName(), done.getNextDue())));
            } else {
                results.setValue(new ConsumableEvent<>(new MaintenanceResult(
                        MaintenanceTexts.of(result.getError()), task.getName(), null)));
            }
        });
    }

    /**
     * Tells whether the sheet's fields differ from what the sheet opened with.
     *
     * @param editingId the id of the task being edited, null when adding
     * @param name the typed name, required
     * @param interval the typed interval, required
     * @param note the typed note, required
     * @return true when something changed
     */
    public boolean isDirty(@Nullable String editingId, @NonNull String name, @NonNull String interval,
            @NonNull String note) {
        MaintenanceTask existing = editingId == null ? null : findTask(editingId);
        DirtyTracker tracker = existing == null
                ? DirtyTracker.startingWith("", "", "")
                : DirtyTracker.startingWith(existing.getName(), String.valueOf(existing.getIntervalDays()),
                        existing.getNote());
        return tracker.isDirty(TextNormalizer.singleLine(Objects.requireNonNull(name, "name")),
                Objects.requireNonNull(interval, "interval").trim(),
                TextNormalizer.multiLine(Objects.requireNonNull(note, "note")));
    }

    /**
     * Checks the sheet's fields without saving.
     *
     * @param name the typed name, required
     * @param interval the typed number of days, required
     * @param note the typed note, required
     * @return the problems, each for its own field; empty when the task is fine
     */
    @NonNull
    public Set<MaintenanceFormError> check(@NonNull String name, @NonNull String interval, @NonNull String note) {
        Set<MaintenanceFormError> errors = EnumSet.noneOf(MaintenanceFormError.class);
        String cleanName = TextNormalizer.singleLine(Objects.requireNonNull(name, "name"));
        if (cleanName.isEmpty()) {
            errors.add(MaintenanceFormError.NAME_REQUIRED);
        } else if (cleanName.length() > MaintenanceTask.MAX_NAME_LENGTH) {
            errors.add(MaintenanceFormError.NAME_TOO_LONG);
        }
        String days = Objects.requireNonNull(interval, "interval").trim();
        if (days.isEmpty()) {
            errors.add(MaintenanceFormError.INTERVAL_REQUIRED);
        } else if (parseDays(days) == null) {
            errors.add(MaintenanceFormError.INTERVAL_OUT_OF_RANGE);
        }
        if (TextNormalizer.multiLine(Objects.requireNonNull(note, "note")).length()
                > MaintenanceTask.MAX_NOTE_LENGTH) {
            errors.add(MaintenanceFormError.NOTE_TOO_LONG);
        }
        return errors;
    }

    /**
     * Checks the fields and saves the task. A new task is first due one interval from today. When an
     * existing task's interval changes, its next due date is moved to one interval after the day it
     * was last done (or after the day it was created when it was never done).
     *
     * @param editingId the id of the task being edited, null when adding
     * @param name the typed name, required
     * @param interval the typed number of days, required
     * @param note the typed note, required
     * @return the field problems; empty when the save started (or failed outside the fields, see
     *         {@link #getFailures()})
     */
    @NonNull
    public Set<MaintenanceFormError> save(@Nullable String editingId, @NonNull String name,
            @NonNull String interval, @NonNull String note) {
        Set<MaintenanceFormError> errors = check(name, interval, note);
        if (!errors.isEmpty()) {
            return errors;
        }
        if (!networkStatus.isOnline()) {
            failures.setValue(new ConsumableEvent<>(MaintenanceMessage.NEEDS_INTERNET));
            return errors;
        }
        MaintenanceTask existing = editingId == null ? null : findTask(editingId);
        if (editingId != null && existing == null) {
            failures.setValue(new ConsumableEvent<>(MaintenanceMessage.NOT_FOUND));
            return errors;
        }
        int days = Objects.requireNonNull(parseDays(interval.trim()));
        MaintenanceTask task;
        if (existing == null) {
            task = new MaintenanceTask.Builder().name(name).intervalDays(days).note(note)
                    .nextDue(today().plusDays(days)).createdAt(clock.instant()).updatedAt(clock.instant()).build();
        } else {
            LocalDate nextDue = existing.getNextDue();
            if (days != existing.getIntervalDays()) {
                LocalDate base = existing.getLastDone() != null ? existing.getLastDone()
                        : existing.getCreatedAt().atZone(ReportRange.ZONE).toLocalDate();
                nextDue = base.plusDays(days);
            }
            task = existing.toBuilder().name(name).intervalDays(days).note(note).nextDue(nextDue)
                    .updatedAt(clock.instant()).build();
        }
        saving.setValue(true);
        MaintenanceMessage success = existing == null ? MaintenanceMessage.ADDED : MaintenanceMessage.SAVED;
        maintenance.save(task, result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                MaintenanceResult done = new MaintenanceResult(success, result.getValue().getName(),
                        result.getValue().getNextDue());
                results.setValue(new ConsumableEvent<>(done));
                closeSheet.setValue(new ConsumableEvent<>(done));
            } else {
                failures.setValue(new ConsumableEvent<>(MaintenanceTexts.of(result.getError())));
            }
        });
        return errors;
    }

    /**
     * Deletes a task; the caller has asked "Are you sure?" already.
     *
     * @param id the task id, required
     */
    public void delete(@NonNull String id) {
        Objects.requireNonNull(id, "id");
        if (!networkStatus.isOnline()) {
            failures.setValue(new ConsumableEvent<>(MaintenanceMessage.NEEDS_INTERNET));
            return;
        }
        saving.setValue(true);
        maintenance.delete(id, result -> {
            saving.setValue(false);
            if (result.isSuccess()) {
                MaintenanceResult done = new MaintenanceResult(MaintenanceMessage.DELETED, null, null);
                results.setValue(new ConsumableEvent<>(done));
                closeSheet.setValue(new ConsumableEvent<>(done));
            } else {
                failures.setValue(new ConsumableEvent<>(MaintenanceTexts.of(result.getError())));
            }
        });
    }

    /**
     * Works out the day the next one would be due for a typed interval.
     *
     * @param interval the typed number of days, required
     * @return the date, or null when the text is not a valid interval
     */
    @Nullable
    public LocalDate firstDueFor(@NonNull String interval) {
        Integer days = parseDays(Objects.requireNonNull(interval, "interval").trim());
        return days == null ? null : today().plusDays(days);
    }

    @Nullable
    private static Integer parseDays(String text) {
        try {
            int days = Integer.parseInt(text);
            return days >= MaintenanceTask.MIN_INTERVAL_DAYS && days <= MaintenanceTask.MAX_INTERVAL_DAYS
                    ? days : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void attach() {
        subscription.attach(maintenance.observeTasks());
    }

    private void seedPresets() {
        if (!networkStatus.isOnline()) {
            seedFailed.setValue(true);
            return;
        }
        maintenance.seedPresetsIfEmpty(result -> seedFailed.setValue(!result.isSuccess()));
    }

    private void onTasks(Result<List<MaintenanceTask>> result) {
        if (result.isSuccess()) {
            latest = result.getValue();
            state.setValue(UiState.success(MaintenanceContent.of(latest, today())));
            return;
        }
        AppError error = result.getError();
        state.setValue(UiState.error(error, null));
    }
}
