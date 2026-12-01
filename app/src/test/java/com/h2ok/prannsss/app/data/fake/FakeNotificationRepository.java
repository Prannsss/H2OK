package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.NotificationRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory {@link NotificationRepository}. {@link FakeOrderRepository} adds a notification here on
 * every buyer-visible status change; tests can also {@link #add} one directly.
 */
public class FakeNotificationRepository implements NotificationRepository {

    private final Map<String, Map<String, BuyerNotification>> byUser = new HashMap<>();
    private final Map<String, MutableLiveData<Result<List<BuyerNotification>>>> inboxLive = new HashMap<>();
    private final Map<String, MutableLiveData<Result<Integer>>> unreadLive = new HashMap<>();
    private AppError failure;
    private int idCounter;

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /**
     * Adds a notification to a buyer's inbox, as the batched order write does.
     *
     * @param uid the buyer
     * @param notification the notification; an id of {@code new} gets a fresh one
     * @return the stored notification
     */
    @NonNull
    public BuyerNotification add(@NonNull String uid, @NonNull BuyerNotification notification) {
        BuyerNotification stored = BuyerNotification.NEW_ID.equals(notification.getId())
                ? notification.withId("n" + (++idCounter)) : notification;
        byUser.computeIfAbsent(uid, k -> new LinkedHashMap<>()).put(stored.getId(), stored);
        publish(uid);
        return stored;
    }

    /**
     * Returns a buyer's notifications, newest first.
     *
     * @param uid the buyer
     * @return the notifications
     */
    @NonNull
    public List<BuyerNotification> getAll(@NonNull String uid) {
        return sorted(uid);
    }

    @NonNull
    @Override
    public LiveData<Result<List<BuyerNotification>>> observeInbox(@NonNull String uid) {
        MutableLiveData<Result<List<BuyerNotification>>> live = inboxLive.computeIfAbsent(uid,
                k -> new MutableLiveData<>());
        publish(uid);
        return live;
    }

    @NonNull
    @Override
    public LiveData<Result<Integer>> observeUnreadCount(@NonNull String uid) {
        MutableLiveData<Result<Integer>> live = unreadLive.computeIfAbsent(uid, k -> new MutableLiveData<>());
        publish(uid);
        return live;
    }

    @Override
    public void markRead(@NonNull String uid, @NonNull String id, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Map<String, BuyerNotification> inbox = byUser.get(uid);
        BuyerNotification found = inbox == null ? null : inbox.get(id);
        if (found == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No notification " + id)));
            return;
        }
        inbox.put(id, found.asRead());
        publish(uid);
        callback.onResult(Result.success(null));
    }

    @Override
    public void markAllRead(@NonNull String uid, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Map<String, BuyerNotification> inbox = byUser.get(uid);
        if (inbox != null) {
            inbox.replaceAll((id, n) -> n.asRead());
        }
        publish(uid);
        callback.onResult(Result.success(null));
    }

    private List<BuyerNotification> sorted(String uid) {
        Map<String, BuyerNotification> inbox = byUser.get(uid);
        List<BuyerNotification> list = new ArrayList<>(inbox == null ? List.of() : inbox.values());
        // Newest first; the later of two equal times (added later) comes first.
        Collections.reverse(list);
        list.sort(Comparator.comparing(BuyerNotification::getCreatedAt).reversed());
        return List.copyOf(list);
    }

    private void publish(String uid) {
        List<BuyerNotification> list = sorted(uid);
        MutableLiveData<Result<List<BuyerNotification>>> inbox = inboxLive.get(uid);
        if (inbox != null) {
            inbox.setValue(Result.success(list));
        }
        MutableLiveData<Result<Integer>> unread = unreadLive.get(uid);
        if (unread != null) {
            unread.setValue(Result.success((int) list.stream().filter(n -> !n.isRead()).count()));
        }
    }
}
