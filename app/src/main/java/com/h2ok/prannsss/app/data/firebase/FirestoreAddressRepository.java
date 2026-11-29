package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.domain.model.Address;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import javax.inject.Inject;

/** Firestore-backed {@link AddressRepository} for {@code users/{uid}/addresses}. */
public final class FirestoreAddressRepository implements AddressRepository {

    private static final Comparator<Address> DISPLAY_ORDER = (a, b) -> {
        if (a.isDefault() != b.isDefault()) {
            return a.isDefault() ? -1 : 1;
        }
        return a.getLine().compareToIgnoreCase(b.getLine());
    };

    private final FirebaseFirestore db;

    @Inject
    public FirestoreAddressRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference col(String uid) {
        return db.collection(FirestorePaths.USERS).document(uid)
                .collection(FirestorePaths.ADDRESSES);
    }

    @NonNull
    @Override
    public LiveData<Result<List<Address>>> observeAddresses(@NonNull String uid) {
        return new SnapshotLiveData<>(sink -> col(uid).addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
                return;
            }
            try {
                List<Address> list = new ArrayList<>();
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    list.add(AddressMapper.fromMap(doc.getId(), doc.getData()));
                }
                list.sort(DISPLAY_ORDER);
                sink.accept(Result.success(List.copyOf(list)));
            } catch (RuntimeException e) {
                sink.accept(Result.failure(TaskResults.corrupt(e)));
            }
        }));
    }

    @Override
    public void save(@NonNull String uid, @NonNull Address address,
            @NonNull Callback<Address> callback) {
        col(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
                return;
            }
            QuerySnapshot existing = task.getResult();
            String id = address.getId();
            boolean otherDefault = false;
            WriteBatch batch = db.batch();
            for (DocumentSnapshot doc : existing.getDocuments()) {
                if (doc.getId().equals(id)) {
                    continue;
                }
                if (Boolean.TRUE.equals(doc.getBoolean(FirestorePaths.IS_DEFAULT))) {
                    otherDefault = true;
                    if (address.isDefault()) {
                        batch.update(doc.getReference(), FirestorePaths.IS_DEFAULT, false);
                    }
                }
            }
            Address toStore = address.withDefault(address.isDefault() || !otherDefault);
            Map<String, Object> data = AddressMapper.toMap(toStore);
            Address stored;
            if (id == null) {
                com.google.firebase.firestore.DocumentReference ref = col(uid).document();
                data.put(FirestorePaths.CREATED_AT, FieldValue.serverTimestamp());
                batch.set(ref, data);
                stored = toStore.toBuilder().id(ref.getId()).build();
            } else {
                batch.update(col(uid).document(id), data);
                stored = toStore;
            }
            batch.commit().addOnCompleteListener(t -> {
                if (t.isSuccessful()) {
                    callback.onResult(Result.success(stored));
                } else {
                    TaskResults.fail(callback, t.getException());
                }
            });
        });
    }

    @Override
    public void delete(@NonNull String uid, @NonNull String addressId,
            @NonNull Callback<Void> callback) {
        col(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
                return;
            }
            WriteBatch batch = db.batch();
            boolean wasDefault = false;
            DocumentSnapshot oldest = null;
            for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                if (doc.getId().equals(addressId)) {
                    wasDefault = Boolean.TRUE.equals(doc.getBoolean(FirestorePaths.IS_DEFAULT));
                } else if (oldest == null || isOlder(doc, oldest)) {
                    oldest = doc;
                }
            }
            batch.delete(col(uid).document(addressId));
            if (wasDefault && oldest != null) {
                batch.update(oldest.getReference(), FirestorePaths.IS_DEFAULT, true);
            }
            TaskResults.deliverVoid(batch.commit(), callback);
        });
    }

    private static boolean isOlder(DocumentSnapshot a, DocumentSnapshot b) {
        Timestamp ta = created(a);
        Timestamp tb = created(b);
        int cmp = ta.compareTo(tb);
        return cmp != 0 ? cmp < 0 : a.getId().compareTo(b.getId()) < 0;
    }

    private static Timestamp created(DocumentSnapshot doc) {
        Timestamp ts = doc.getTimestamp(FirestorePaths.CREATED_AT,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        return ts != null ? ts : new Timestamp(0, 0);
    }

    @Override
    public void setDefault(@NonNull String uid, @NonNull String addressId,
            @NonNull Callback<Void> callback) {
        col(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
                return;
            }
            WriteBatch batch = db.batch();
            boolean found = false;
            for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                boolean target = doc.getId().equals(addressId);
                found |= target;
                boolean current = Boolean.TRUE.equals(doc.getBoolean(FirestorePaths.IS_DEFAULT));
                if (current != target) {
                    batch.update(doc.getReference(), FirestorePaths.IS_DEFAULT, target);
                }
            }
            if (!found) {
                callback.onResult(Result.failure(
                        AppError.of(AppError.Kind.NOT_FOUND, "Address not found: " + addressId)));
                return;
            }
            TaskResults.deliverVoid(batch.commit(), callback);
        });
    }
}
