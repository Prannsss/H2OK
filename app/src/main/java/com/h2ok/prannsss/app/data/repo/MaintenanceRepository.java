package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.time.LocalDate;
import java.util.List;

/** The maintenance tasks of the station (owner only). */
public interface MaintenanceRepository {

    /** Id of a task that has not been saved yet; same value as {@link MaintenanceTask#NEW_ID}. */
    String NEW_ID = MaintenanceTask.NEW_ID;

    /**
     * Observes every task.
     *
     * @return live tasks, soonest due date first, then by name
     */
    @NonNull
    LiveData<Result<List<MaintenanceTask>>> observeTasks();

    /**
     * Saves a task: creates it with a generated id when its id is {@link #NEW_ID}, otherwise updates
     * the stored one.
     *
     * @param task the task, required
     * @param callback receives the saved task (final id) or an error ({@code NOT_FOUND} when updating
     *        one that no longer exists)
     */
    void save(@NonNull MaintenanceTask task, @NonNull Callback<MaintenanceTask> callback);

    /**
     * Marks a task done on a day: sets {@code lastDone} and moves {@code nextDue} by the interval
     * ({@code NextDue.markDone}).
     *
     * @param task the task, required (its id is used; the stored task is read fresh)
     * @param doneOn the day it was done, in Manila, required
     * @param callback receives the updated task or an error ({@code NOT_FOUND})
     */
    void markDone(@NonNull MaintenanceTask task, @NonNull LocalDate doneOn,
            @NonNull Callback<MaintenanceTask> callback);

    /**
     * Deletes a task.
     *
     * @param id the task id, required
     * @param callback receives success or an error ({@code NOT_FOUND})
     */
    void delete(@NonNull String id, @NonNull Callback<Void> callback);

    /**
     * Creates the starting tasks ({@code MaintenancePresets}) when there are no tasks at all; does
     * nothing otherwise, so it is safe to call every time the screen opens.
     *
     * @param callback receives success or an error
     */
    void seedPresetsIfEmpty(@NonNull Callback<Void> callback);
}
