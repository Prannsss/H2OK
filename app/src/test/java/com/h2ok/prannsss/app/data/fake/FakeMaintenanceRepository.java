package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenancePresets;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.maintenance.NextDue;
import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory {@link MaintenanceRepository}; starts empty. New tasks get {@code task1}, {@code task2},
 * ...; {@link #markDone} uses {@code NextDue.markDone}; {@link #seedPresetsIfEmpty} adds the
 * starting tasks only when there are none.
 */
public class FakeMaintenanceRepository implements MaintenanceRepository {

    private final Clock clock;
    private final Map<String, MaintenanceTask> tasks = new LinkedHashMap<>();
    private final MutableLiveData<Result<List<MaintenanceTask>>> live = new MutableLiveData<>();
    private AppError failure;
    private int idCounter;

    /** Creates an empty fake that uses the system clock. */
    public FakeMaintenanceRepository() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Creates an empty fake.
     *
     * @param clock supplies the saved times and today for the presets
     */
    public FakeMaintenanceRepository(@NonNull Clock clock) {
        this.clock = clock;
        publish();
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /** Puts a task directly (keeping its id and times), for test setup. */
    public void putTask(@NonNull MaintenanceTask task) {
        tasks.put(task.getId(), task);
        publish();
    }

    /** Returns the stored task, or null. */
    @Nullable
    public MaintenanceTask getTask(@NonNull String id) {
        return tasks.get(id);
    }

    @NonNull
    @Override
    public LiveData<Result<List<MaintenanceTask>>> observeTasks() {
        return live;
    }

    @Override
    public void save(@NonNull MaintenanceTask task, @NonNull Callback<MaintenanceTask> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        MaintenanceTask saved;
        if (NEW_ID.equals(task.getId())) {
            saved = task.toBuilder().id("task" + (++idCounter)).createdAt(clock.instant())
                    .updatedAt(clock.instant()).build();
        } else {
            MaintenanceTask stored = tasks.get(task.getId());
            if (stored == null) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No task " + task.getId())));
                return;
            }
            saved = task.toBuilder().createdAt(stored.getCreatedAt()).updatedAt(clock.instant()).build();
        }
        tasks.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void markDone(@NonNull MaintenanceTask task, @NonNull LocalDate doneOn,
            @NonNull Callback<MaintenanceTask> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        MaintenanceTask stored = tasks.get(task.getId());
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No task " + task.getId())));
            return;
        }
        MaintenanceTask done = NextDue.markDone(stored, doneOn, clock.instant());
        tasks.put(done.getId(), done);
        publish();
        callback.onResult(Result.success(done));
    }

    @Override
    public void delete(@NonNull String id, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (tasks.remove(id) == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No task " + id)));
            return;
        }
        publish();
        callback.onResult(Result.success(null));
    }

    @Override
    public void seedPresetsIfEmpty(@NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (tasks.isEmpty()) {
            LocalDate today = clock.instant().atZone(ReportRange.ZONE).toLocalDate();
            for (MaintenanceTask preset : MaintenancePresets.create(today, clock.instant())) {
                MaintenanceTask saved = preset.toBuilder().id("task" + (++idCounter)).build();
                tasks.put(saved.getId(), saved);
            }
            publish();
        }
        callback.onResult(Result.success(null));
    }

    private void publish() {
        List<MaintenanceTask> list = new ArrayList<>(tasks.values());
        list.sort(Comparator.comparing(MaintenanceTask::getNextDue).thenComparing(MaintenanceTask::getName)
                .thenComparing(MaintenanceTask::getId));
        live.setValue(Result.success(List.copyOf(list)));
    }
}
