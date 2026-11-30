package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/** Firestore-backed {@link StationRepository} using the {@code station/settings} document. */
public final class FirestoreStationRepository implements StationRepository {

    private final FirebaseFirestore db;

    @Inject
    public FirestoreStationRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private DocumentReference ref() {
        return db.collection(FirestorePaths.STATION).document(FirestorePaths.SETTINGS_DOC);
    }

    @NonNull
    @Override
    public LiveData<Result<StationSettings>> observeSettings() {
        return new SnapshotLiveData<>(sink -> ref().addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
            } else if (snap == null || !snap.exists()) {
                sink.accept(Result.failure(
                        AppError.of(AppError.Kind.NOT_FOUND, "Station settings not found")));
            } else {
                sink.accept(convert(snap));
            }
        }));
    }

    private static Result<StationSettings> convert(DocumentSnapshot snap) {
        Map<String, Object> data = snap.getData();
        try {
            return Result.success(StationSettingsMapper.fromMap(data));
        } catch (RuntimeException e) {
            return Result.failure(TaskResults.corrupt(e));
        }
    }

    @Override
    public void save(@NonNull StationSettings settings, @NonNull Callback<Void> callback) {
        TaskResults.deliverVoid(ref().set(StationSettingsMapper.toMap(settings)), callback);
    }

    @Override
    public void saveSlots(@NonNull List<DeliverySlot> slots, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(slots, "slots");
        Objects.requireNonNull(callback, "callback");
        List<DeliverySlot> normalized;
        try {
            normalized = SlotRules.normalize(slots);
        } catch (IllegalArgumentException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        Map<String, Object> slotField = new HashMap<>();
        slotField.put(FirestorePaths.SLOTS, StationSettingsMapper.slotsToList(normalized));
        DocumentReference ref = ref();
        // Only the slots change: update() keeps every other setting; a missing document is created
        // from the defaults with these slots.
        TaskResults.deliverVoid(db.runTransaction(tx -> {
            if (tx.get(ref).exists()) {
                tx.update(ref, slotField);
            } else {
                Map<String, Object> created = StationSettingsMapper.toMap(StationSettings.defaults());
                created.putAll(slotField);
                tx.set(ref, created);
            }
            return null;
        }), callback);
    }

    @Override
    public void ensureDefaults(@NonNull Callback<Void> callback) {
        DocumentReference ref = ref();
        TaskResults.deliverVoid(db.runTransaction(tx -> {
            if (!tx.get(ref).exists()) {
                tx.set(ref, StationSettingsMapper.toMap(StationSettings.defaults()));
            }
            return null;
        }), callback);
    }
}
