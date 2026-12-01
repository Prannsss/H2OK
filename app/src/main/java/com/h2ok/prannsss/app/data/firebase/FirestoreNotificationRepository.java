package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.NotificationRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link NotificationRepository} over {@code users/{uid}/notifications}.
 *
 * <p>The inbox shows the newest {@value #INBOX_LIMIT}. Marking as read is a plain update (only
 * {@code read} false to true, which is all the Security Rules let a buyer change), so it is applied
 * through {@link LocalWriteAck}: it works offline and the callback does not wait for the server.
 * {@link #markAllRead} is one batch of at most {@value #INBOX_LIMIT} documents.
 */
public final class FirestoreNotificationRepository implements NotificationRepository {

    /** How many notifications the inbox lists and mark-all touches. */
    static final int INBOX_LIMIT = 100;

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     */
    @Inject
    public FirestoreNotificationRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
    }

    @NonNull
    @Override
    public LiveData<Result<List<BuyerNotification>>> observeInbox(@NonNull String uid) {
        Query query = inbox(uid).orderBy(FirestorePaths.CREATED_AT, Query.Direction.DESCENDING)
                .limit(INBOX_LIMIT);
        return QueryLiveData.of(query, BuyerNotificationMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<Integer>> observeUnreadCount(@NonNull String uid) {
        Query unread = inbox(uid).whereEqualTo(FirestorePaths.NOTICE_READ, false);
        return new SnapshotLiveData<>(sink -> unread.addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
            } else {
                sink.accept(Result.success(snap == null ? 0 : snap.size()));
            }
        }));
    }

    @Override
    public void markRead(@NonNull String uid, @NonNull String id, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        DocumentReference ref = inbox(uid).document(id);
        if (!network.isOnline()) {
            // Offline: queue the update; a missing document is reported when it reaches the server.
            WriteBatch batch = db.batch();
            batch.update(ref, FirestorePaths.NOTICE_READ, true);
            writeAck.deliver(batch.commit(), false, null, callback);
            return;
        }
        ref.update(FirestorePaths.NOTICE_READ, true).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(null));
            } else {
                TaskResults.fail(callback, t.getException());
            }
        });
    }

    @Override
    public void markAllRead(@NonNull String uid, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(callback, "callback");
        inbox(uid).whereEqualTo(FirestorePaths.NOTICE_READ, false).limit(INBOX_LIMIT).get()
                .addOnCompleteListener(t -> {
                    if (!t.isSuccessful()) {
                        TaskResults.fail(callback, t.getException());
                        return;
                    }
                    QuerySnapshot snap = t.getResult();
                    if (snap.isEmpty()) {
                        callback.onResult(Result.success(null));
                        return;
                    }
                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        batch.update(doc.getReference(), FirestorePaths.NOTICE_READ, true);
                    }
                    writeAck.deliver(batch.commit(), network.isOnline(), null, callback);
                });
    }

    private CollectionReference inbox(String uid) {
        Objects.requireNonNull(uid, "uid");
        if (uid.isEmpty()) {
            throw new IllegalArgumentException("uid must not be empty");
        }
        return db.collection(FirestorePaths.USERS).document(uid)
                .collection(FirestorePaths.NOTIFICATIONS);
    }
}
