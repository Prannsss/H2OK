package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import java.util.List;

/**
 * A buyer's in-app notification inbox ({@code users/{uid}/notifications/{id}}). The buyer only
 * reads and marks as read; notifications are created by {@link OrderRepository} in the same batch as
 * each buyer-visible status change, so there is no create method here.
 */
public interface NotificationRepository {

    /**
     * Observes the inbox, newest first, live.
     *
     * @param uid the buyer's Firebase uid, required
     * @return the notifications; empty when there are none
     */
    @NonNull
    LiveData<Result<List<BuyerNotification>>> observeInbox(@NonNull String uid);

    /**
     * Observes how many notifications are unread (the badge on the bell).
     *
     * @param uid the buyer's Firebase uid, required
     * @return the unread count, 0 when none
     */
    @NonNull
    LiveData<Result<Integer>> observeUnreadCount(@NonNull String uid);

    /**
     * Marks one notification as read. Marking a read one again succeeds.
     *
     * @param uid the buyer's Firebase uid, required
     * @param id the notification id, required
     * @param callback receives success, or an error ({@code NOT_FOUND} when it does not exist)
     */
    void markRead(@NonNull String uid, @NonNull String id, @NonNull Callback<Void> callback);

    /**
     * Marks every unread notification as read, in one batched write.
     *
     * @param uid the buyer's Firebase uid, required
     * @param callback receives success (also when nothing was unread) or an error
     */
    void markAllRead(@NonNull String uid, @NonNull Callback<Void> callback);
}
