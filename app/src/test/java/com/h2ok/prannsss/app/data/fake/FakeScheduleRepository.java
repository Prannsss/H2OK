package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceSkip;
import com.h2ok.prannsss.app.domain.schedule.Schedule;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory {@link ScheduleRepository}. {@link #save} assigns ids {@code sched1}, {@code sched2}...
 * and stamps {@code updatedAt} with the clock; observers are updated after every write. Skip notes
 * go to the {@link #linkNotifications linked} inbox with their fixed id, once.
 */
public class FakeScheduleRepository implements ScheduleRepository {

    private final Clock clock;
    private final Map<String, Schedule> schedules = new LinkedHashMap<>();
    private final Map<String, MutableLiveData<Result<List<Schedule>>>> mineLive = new java.util.HashMap<>();
    private final MutableLiveData<Result<List<Schedule>>> activeLive = new MutableLiveData<>();
    private NoticeTexts texts = new PlainNoticeTexts();
    private FakeNotificationRepository notifications;
    private AppError failure;
    private int idCounter;

    /** Creates an empty fake that uses the system clock. */
    public FakeScheduleRepository() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Creates an empty fake.
     *
     * @param clock stamps {@code updatedAt}
     */
    public FakeScheduleRepository(@NonNull Clock clock) {
        this.clock = clock;
    }

    /**
     * Links the fake inbox for skip notes.
     *
     * @param repository the inbox, or null to stop writing notes
     */
    public void linkNotifications(@Nullable FakeNotificationRepository repository) {
        this.notifications = repository;
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /**
     * Puts a schedule in the store as it is (keeps its id), for test setup.
     *
     * @param schedule a saved schedule, with a real id
     */
    public void seed(@NonNull Schedule schedule) {
        schedules.put(schedule.getId(), schedule);
        publish();
    }

    /**
     * Returns every stored schedule.
     *
     * @return the schedules in insertion order
     */
    @NonNull
    public List<Schedule> getAll() {
        return List.copyOf(schedules.values());
    }

    @NonNull
    @Override
    public LiveData<Result<List<Schedule>>> observeMySchedules(@NonNull String buyerUid) {
        MutableLiveData<Result<List<Schedule>>> live = mineLive.computeIfAbsent(buyerUid,
                k -> new MutableLiveData<>());
        publish();
        return live;
    }

    @NonNull
    @Override
    public LiveData<Result<List<Schedule>>> observeAllActive() {
        publish();
        return activeLive;
    }

    @Override
    public void save(@NonNull Schedule schedule, @NonNull Callback<Schedule> callback) {
        if (fail(callback)) {
            return;
        }
        Schedule saved = NEW_ID.equals(schedule.getId())
                ? schedule.withId("sched" + (++idCounter)) : schedule;
        saved = saved.toBuilder().updatedAt(clock.instant()).build();
        schedules.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void setActive(@NonNull String id, boolean active, @NonNull Callback<Void> callback) {
        change(id, s -> s.withActive(active, clock.instant()), callback);
    }

    @Override
    public void setSkipDate(@NonNull String id, @Nullable LocalDate skipDate, @NonNull Callback<Void> callback) {
        change(id, s -> s.withSkipDate(skipDate, clock.instant()), callback);
    }

    @Override
    public void delete(@NonNull String id, @NonNull Callback<Void> callback) {
        if (fail(callback)) {
            return;
        }
        schedules.remove(id);
        publish();
        callback.onResult(Result.success(null));
    }

    @Override
    public void recordSkip(@NonNull OccurrenceSkip skip, @NonNull StatusNotice notice,
            @NonNull Callback<Boolean> callback) {
        if (fail(callback)) {
            return;
        }
        String uid = skip.getSchedule().getBuyerUid();
        if (notifications == null) {
            callback.onResult(Result.success(false));
            return;
        }
        for (BuyerNotification existing : notifications.getAll(uid)) {
            if (existing.getId().equals(skip.getNotificationId())) {
                callback.onResult(Result.success(false));
                return;
            }
        }
        notifications.add(uid, notice.toNotification(texts, clock.instant()).withId(skip.getNotificationId()));
        callback.onResult(Result.success(true));
    }

    private void change(String id, java.util.function.UnaryOperator<Schedule> edit, Callback<Void> callback) {
        if (fail(callback)) {
            return;
        }
        Schedule stored = schedules.get(id);
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No schedule " + id)));
            return;
        }
        schedules.put(id, edit.apply(stored));
        publish();
        callback.onResult(Result.success(null));
    }

    private boolean fail(Callback<?> callback) {
        if (failure == null) {
            return false;
        }
        callback.onResult(Result.failure(failure));
        return true;
    }

    private void publish() {
        List<Schedule> newestFirst = new ArrayList<>(schedules.values());
        newestFirst.sort(Comparator.comparing(Schedule::getCreatedAt).reversed());
        for (Map.Entry<String, MutableLiveData<Result<List<Schedule>>>> e : mineLive.entrySet()) {
            List<Schedule> mine = new ArrayList<>();
            for (Schedule s : newestFirst) {
                if (s.getBuyerUid().equals(e.getKey())) {
                    mine.add(s);
                }
            }
            e.getValue().setValue(Result.success(List.copyOf(mine)));
        }
        List<Schedule> active = new ArrayList<>();
        for (Schedule s : newestFirst) {
            if (s.isActive()) {
                active.add(s);
            }
        }
        activeLive.setValue(Result.success(List.copyOf(active)));
    }
}
