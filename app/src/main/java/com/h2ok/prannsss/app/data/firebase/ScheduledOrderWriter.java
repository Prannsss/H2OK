package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderIds;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Creates the order a schedule makes for one delivery date (Stage 6), at most once.
 *
 * <p>One Firestore transaction, online only: read {@code orders/{fixedId}} (the id is
 * {@code sched_{scheduleId}_{yyyyMMdd}}); if it exists, whatever its status, do nothing and report
 * {@code false}. Otherwise read {@code station/counters} (missing counts as 1), write the order with
 * its real {@code WR-} number and {@code numberPending: false}, write the counter plus one together
 * with {@code lastOrderId}, and write the buyer's "booked" note (id auto) in the same commit. Because
 * the id is fixed, a second phone running the same job at the same moment either sees the order in its
 * read or has its transaction retried by Firestore and then sees it; one order is made, never two. The
 * Security Rules refuse a second create of an existing id as well.
 *
 * <p>It needs a connection because a queued create could later collide with the counter or with an
 * order another phone made (the callback then fails with {@code NETWORK} and the job tries again on
 * its next run).
 */
public final class ScheduledOrderWriter {

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final Clock clock;
    private final NoticeTexts noticeTexts;

    /**
     * Creates the writer.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param clock gives the time of the notification
     * @param noticeTexts the buyer-facing words of the "booked" note
     */
    @Inject
    public ScheduledOrderWriter(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull Clock clock, @NonNull NoticeTexts noticeTexts) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.noticeTexts = Objects.requireNonNull(noticeTexts, "noticeTexts");
    }

    /**
     * Creates the order if it does not exist yet.
     *
     * @param order the SCHEDULE order with its fixed id, required
     * @param notice the "booked" message, or null for none
     * @param callback receives true when created, false when the id already existed, or an error
     */
    public void create(@NonNull Order order, @Nullable StatusNotice notice, @NonNull Callback<Boolean> callback) {
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(callback, "callback");
        String problem = problemWith(order);
        if (problem != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem)));
            return;
        }
        if (!network.isOnline()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK,
                    "You need an internet connection to create a scheduled order")));
            return;
        }
        DocumentReference orderRef = db.collection(FirestorePaths.ORDERS).document(order.getId());
        DocumentReference counters = db.collection(FirestorePaths.STATION).document(FirestorePaths.COUNTERS_DOC);
        db.runTransaction(txn -> {
            // Every read first: Firestore refuses a read after a write.
            DocumentSnapshot existing = txn.get(orderRef);
            if (existing.exists()) {
                return false;
            }
            DocumentSnapshot counter = txn.get(counters);
            SaleWriteMath.NumberTake take = SaleWriteMath.takeNumber(
                    counter.exists() ? counter.getLong(FirestorePaths.NEXT_ORDER_NUMBER) : null);
            OrderNumber number = OrderNumber.assigned(take.getNumber());
            txn.set(orderRef, OrderMapper.toMap(order.withNumber(number)));
            Map<String, Object> next = new HashMap<>();
            next.put(FirestorePaths.NEXT_ORDER_NUMBER, take.getNextToStore());
            next.put(FirestorePaths.LAST_ORDER_ID, order.getId());
            if (counter.exists()) {
                txn.update(counters, next);
            } else {
                txn.set(counters, next);
            }
            if (notice != null) {
                DocumentReference noteRef = db.collection(FirestorePaths.USERS)
                        .document(order.getBuyerUid())
                        .collection(FirestorePaths.NOTIFICATIONS).document();
                txn.set(noteRef, BuyerNotificationMapper.toMap(
                        notice.withOrderNumber(number.getValue()).toNotification(noticeTexts, clock.instant())));
            }
            return true;
        }).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(t.getResult()));
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    @Nullable
    private static String problemWith(Order order) {
        if (order.getChannel() != Channel.SCHEDULE || !order.isScheduled()) {
            return "Only a schedule order can be created here";
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            return "A new scheduled order must be pending";
        }
        if (order.getBuyerUid() == null) {
            return "A scheduled order needs a buyer";
        }
        if (!order.getId().startsWith(ScheduledOrderIds.idPrefix(order.getScheduleId()))) {
            return "A scheduled order needs the id sched_{scheduleId}_{yyyyMMdd}";
        }
        return null;
    }
}
