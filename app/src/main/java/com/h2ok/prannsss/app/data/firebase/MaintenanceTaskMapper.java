package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link MaintenanceTask} to and from a {@code maintenance} document: {@code name},
 * {@code intervalDays}, {@code lastDone} (text yyyy-MM-dd, or null when never done),
 * {@code nextDue} (text yyyy-MM-dd), {@code note} (text, or null), {@code createdAt} and
 * {@code updatedAt} (timestamps). lastDone and note are always written, so a stored document has
 * exactly these seven keys.
 */
public final class MaintenanceTaskMapper {

    private MaintenanceTaskMapper() {
    }

    /**
     * Converts a task to its stored fields (all seven).
     *
     * @param task the task
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull MaintenanceTask task) {
        Objects.requireNonNull(task, "task");
        Map<String, Object> map = editableMap(task);
        map.put(FirestorePaths.CREATED_AT, FieldCodec.timestamp(task.getCreatedAt()));
        return map;
    }

    /**
     * Converts a task to the fields an edit changes: everything except {@code createdAt}.
     *
     * @param task the task
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> editableMap(@NonNull MaintenanceTask task) {
        Objects.requireNonNull(task, "task");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NAME, task.getName());
        map.put(FirestorePaths.MAINTENANCE_INTERVAL_DAYS, (long) task.getIntervalDays());
        map.put(FirestorePaths.MAINTENANCE_LAST_DONE,
                task.getLastDone() == null ? null : task.getLastDone().toString());
        map.put(FirestorePaths.MAINTENANCE_NEXT_DUE, task.getNextDue().toString());
        map.put(FirestorePaths.NOTE, task.getNote());
        map.put(FirestorePaths.UPDATED_AT, FieldCodec.timestamp(task.getUpdatedAt()));
        return map;
    }

    /**
     * Rebuilds a task.
     *
     * @param id the document id
     * @param data the document data
     * @return the task
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    @NonNull
    public static MaintenanceTask fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        String lastDone = MapReader.optionalString(data, FirestorePaths.MAINTENANCE_LAST_DONE);
        return new MaintenanceTask.Builder()
                .id(id)
                .name(MapReader.requireString(data, FirestorePaths.NAME))
                .intervalDays((int) MapReader.number(data, FirestorePaths.MAINTENANCE_INTERVAL_DAYS))
                .lastDone(lastDone == null ? null : ExpenseMapper.parseDate(lastDone))
                .nextDue(ExpenseMapper.parseDate(
                        MapReader.requireString(data, FirestorePaths.MAINTENANCE_NEXT_DUE)))
                .note(MapReader.optionalString(data, FirestorePaths.NOTE))
                .createdAt(FieldCodec.instant(data, FirestorePaths.CREATED_AT))
                .updatedAt(FieldCodec.instant(data, FirestorePaths.UPDATED_AT))
                .build();
    }
}
