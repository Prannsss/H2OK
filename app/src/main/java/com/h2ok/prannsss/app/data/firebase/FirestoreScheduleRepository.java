package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.order.NoticeTexts;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceSkip;
import com.h2ok.prannsss.app.domain.schedule.Schedule;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link ScheduleRepository}.
 *
 * <h2>Offline</h2>
 * Saving, pausing, skipping and deleting a schedule move no money, so they are plain writes handed to
 * {@link LocalWriteAck}: offline they are queued and acknowledged at once (the Security Rules still
 * judge them on upload), online the server result is reported. {@link #recordSkip} is a transaction
 * (create-if-absent) and needs a connection; offline it fails with {@code NETWORK} and the next run of
 * the job tries again.
 *
 * <h2>Queries</h2>
 * {@link #observeMySchedules} filters by {@code buyerUid} (required by the rules) and sorts by
 * {@code createdAt} descending, which needs the composite index {@code schedules(buyerUid ASC,
 * createdAt DESC)}. {@link #observeAllActive} is a single equality filter on {@code active} (owner
 * only); it needs no index and the order is not defined.
 */
public final class FirestoreScheduleRepository implements ScheduleRepository {

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final Clock clock;
    private final NoticeTexts noticeTexts;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param clock gives the time of each write
     * @param noticeTexts the buyer-facing words of the "skipped" note
     */
    @Inject
    public FirestoreScheduleRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull Clock clock, @NonNull NoticeTexts noticeTexts) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.noticeTexts = Objects.requireNonNull(noticeTexts, "noticeTexts");
    }

    @NonNull
    @Override
    public LiveData<Result<List<Schedule>>> observeMySchedules(@NonNull String buyerUid) {
        Objects.requireNonNull(buyerUid, "buyerUid");
        Query query = db.collection(FirestorePaths.SCHEDULES)
                .whereEqualTo(FirestorePaths.BUYER_UID, buyerUid)
                .orderBy(FirestorePaths.CREATED_AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, ScheduleMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<Schedule>>> observeAllActive() {
        Query query = db.collection(FirestorePaths.SCHEDULES)
                .whereEqualTo(FirestorePaths.ACTIVE, true);
        return QueryLiveData.of(query, ScheduleMapper::fromMap);
    }

    @Override
    public void save(@NonNull Schedule schedule, @NonNull Callback<Schedule> callback) {
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        boolean isNew = Schedule.NEW_ID.equals(schedule.getId());
        DocumentReference ref = isNew
                ? db.collection(FirestorePaths.SCHEDULES).document()
                : scheduleRef(schedule.getId());
        Schedule.Builder builder = schedule.toBuilder().id(ref.getId()).updatedAt(now);
        if (isNew) {
            builder.createdAt(now);
        }
        Schedule saved = builder.build();
        // set() replaces the document; the rules keep createdAt and the buyer unchanged on update.
        writeAck.deliver(ref.set(ScheduleMapper.toMap(saved)), network.isOnline(), saved, callback);
    }

    @Override
    public void setActive(@NonNull String id, boolean active, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        writeAck.deliver(scheduleRef(id).update(ScheduleMapper.activeFields(active, clock.instant())),
                network.isOnline(), null, callback);
    }

    @Override
    public void setSkipDate(@NonNull String id, @Nullable LocalDate skipDate,
            @NonNull Callback<Void> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        writeAck.deliver(scheduleRef(id).update(ScheduleMapper.skipDateFields(skipDate, clock.instant())),
                network.isOnline(), null, callback);
    }

    @Override
    public void delete(@NonNull String id, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        WriteBatch batch = db.batch();
        batch.delete(scheduleRef(id));
        writeAck.deliver(batch.commit(), network.isOnline(), null, callback);
    }

    @Override
    public void recordSkip(@NonNull OccurrenceSkip skip, @NonNull StatusNotice notice,
            @NonNull Callback<Boolean> callback) {
        Objects.requireNonNull(skip, "skip");
        Objects.requireNonNull(notice, "notice");
        Objects.requireNonNull(callback, "callback");
        if (!network.isOnline()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK,
                    "You need an internet connection to record a skipped delivery")));
            return;
        }
        BuyerNotification note = notice.toNotification(noticeTexts, clock.instant())
                .withId(skip.getNotificationId());
        DocumentReference ref = db.collection(FirestorePaths.USERS)
                .document(skip.getSchedule().getBuyerUid())
                .collection(FirestorePaths.NOTIFICATIONS).document(note.getId());
        // Create-if-absent: the note has a fixed id, so running the job on both phones (or again the
        // next hour) leaves exactly one note.
        db.runTransaction(txn -> {
            DocumentSnapshot existing = txn.get(ref);
            if (existing.exists()) {
                return false;
            }
            txn.set(ref, BuyerNotificationMapper.toMap(note));
            return true;
        }).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(t.getResult()));
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    private DocumentReference scheduleRef(String id) {
        return db.collection(FirestorePaths.SCHEDULES).document(id);
    }
}
