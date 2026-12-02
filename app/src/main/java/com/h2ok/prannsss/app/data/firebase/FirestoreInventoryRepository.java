package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.StockMovement;
import com.h2ok.prannsss.app.domain.model.StockMovementType;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/** Firestore-backed {@link InventoryRepository}. */
public final class FirestoreInventoryRepository implements InventoryRepository {

    private final FirebaseFirestore db;

    @Inject
    public FirestoreInventoryRepository(FirebaseFirestore db) {
        this.db = db;
    }

    @NonNull
    @Override
    public LiveData<Result<List<InventoryItem>>> observeItems() {
        return QueryLiveData.of(
                db.collection(FirestorePaths.INVENTORY).orderBy(FirestorePaths.NAME),
                InventoryItemMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<StockMovement>>> observeMovements(@NonNull String itemId,
            int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be above zero: " + limit);
        }
        Query query = db.collection(FirestorePaths.STOCK_MOVEMENTS)
                .whereEqualTo(FirestorePaths.ITEM_ID, itemId)
                .orderBy(FirestorePaths.AT, Query.Direction.DESCENDING)
                .limit(limit);
        return QueryLiveData.of(query, StockMovementMapper::fromMap);
    }

    @NonNull
    @Override
    public LiveData<Result<List<StockMovement>>> observeStockInsBetween(@NonNull Instant start,
            @NonNull Instant end) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        // type == in plus an at range uses the (type, at desc) index.
        Query query = db.collection(FirestorePaths.STOCK_MOVEMENTS)
                .whereEqualTo(FirestorePaths.TYPE, FieldCodec.write(StockMovementType.IN))
                .whereGreaterThanOrEqualTo(FirestorePaths.AT, FieldCodec.timestamp(start))
                .whereLessThan(FirestorePaths.AT, FieldCodec.timestamp(end))
                .orderBy(FirestorePaths.AT, Query.Direction.DESCENDING);
        return QueryLiveData.of(query, StockMovementMapper::fromMap);
    }

    @Override
    public void saveItem(@NonNull InventoryItem item, @NonNull Callback<InventoryItem> callback) {
        DocumentReference ref = NEW_ID.equals(item.getId())
                ? db.collection(FirestorePaths.INVENTORY).document()
                : db.collection(FirestorePaths.INVENTORY).document(item.getId());
        InventoryItem saved = InventoryItem.of(ref.getId(), item.getName(), item.getUnit(),
                item.getOnHand(), item.getReorderLevel(), item.getLastStockInAt());
        // Merge so on-hand and last stock-in are never overwritten from the client.
        ref.set(InventoryItemMapper.toEditableMap(saved), SetOptions.merge())
                .addOnCompleteListener(t -> {
                    if (t.isSuccessful()) {
                        callback.onResult(Result.success(saved));
                    } else {
                        TaskResults.fail(callback, t.getException());
                    }
                });
    }

    @Override
    public void record(@NonNull StockMovement movement, @NonNull Callback<Void> callback) {
        if (movement.getType() != StockMovementType.IN
                && movement.getType() != StockMovementType.ADJUST) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "Only stock in and adjust movements can be recorded here")));
            return;
        }
        DocumentReference movementRef = db.collection(FirestorePaths.STOCK_MOVEMENTS).document();
        DocumentReference itemRef = db.collection(FirestorePaths.INVENTORY)
                .document(movement.getItemId());
        Map<String, Object> itemUpdate = new HashMap<>();
        itemUpdate.put(FirestorePaths.ON_HAND_MILLI,
                FieldValue.increment(movement.getQty().getMilli()));
        if (movement.getType() == StockMovementType.IN) {
            itemUpdate.put(FirestorePaths.LAST_STOCK_IN_AT, FieldCodec.timestamp(movement.getAt()));
        }
        WriteBatch batch = db.batch();
        batch.set(movementRef, StockMovementMapper.toMap(movement));
        batch.update(itemRef, itemUpdate);
        TaskResults.deliverVoid(batch.commit(), callback);
    }
}
