package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenancePresets;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.maintenance.NextDue;
import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link MaintenanceRepository}.
 *
 * <p>The tasks are listened to as one small collection ordered by {@code nextDue} (text
 * yyyy-MM-dd); ties are broken by name on the phone, so no composite index is needed. Edits are
 * acknowledged by {@link LocalWriteAck} like other owner edits (queued when offline).
 * {@link #markDone} reads the stored task in a transaction when online so a task edited on another
 * phone is not overwritten with stale values; offline it uses the task it was given. The three
 * starting tasks have fixed ids ({@link FirestorePaths#PRESET_FILTER_ID} and so on), so two phones
 * that seed at the same moment write the same documents instead of making duplicates.
 */
public final class FirestoreMaintenanceRepository implements MaintenanceRepository {

    private static final Comparator<MaintenanceTask> SOONEST_DUE = Comparator
            .comparing(MaintenanceTask::getNextDue)
            .thenComparing(MaintenanceTask::getName)
            .thenComparing(MaintenanceTask::getId);

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final Clock clock;
    private final PresetSeedMarker seedMarker;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param clock gives the saved times and today for the starting tasks
     * @param seedMarker remembers that the starting tasks were added, so deleted ones stay deleted
     */
    @Inject
    public FirestoreMaintenanceRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull Clock clock, @NonNull PresetSeedMarker seedMarker) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.seedMarker = Objects.requireNonNull(seedMarker, "seedMarker");
    }

    @NonNull
    @Override
    public LiveData<Result<List<MaintenanceTask>>> observeTasks() {
        Query query = db.collection(FirestorePaths.MAINTENANCE)
                .orderBy(FirestorePaths.MAINTENANCE_NEXT_DUE);
        return Transformations.map(QueryLiveData.of(query, MaintenanceTaskMapper::fromMap),
                FirestoreMaintenanceRepository::sorted);
    }

    private static Result<List<MaintenanceTask>> sorted(Result<List<MaintenanceTask>> result) {
        if (!result.isSuccess()) {
            return result;
        }
        List<MaintenanceTask> list = new ArrayList<>(result.getValue());
        list.sort(SOONEST_DUE);
        return Result.success(List.copyOf(list));
    }

    @Override
    public void save(@NonNull MaintenanceTask task, @NonNull Callback<MaintenanceTask> callback) {
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        WriteBatch batch = db.batch();
        MaintenanceTask saved;
        if (NEW_ID.equals(task.getId())) {
            DocumentReference ref = db.collection(FirestorePaths.MAINTENANCE).document();
            saved = task.toBuilder().id(ref.getId()).createdAt(now).updatedAt(now).build();
            batch.set(ref, MaintenanceTaskMapper.toMap(saved));
        } else {
            DocumentReference ref = db.collection(FirestorePaths.MAINTENANCE).document(task.getId());
            saved = task.toBuilder().updatedAt(now).build();
            batch.update(ref, MaintenanceTaskMapper.editableMap(saved));
        }
        writeAck.deliver(batch.commit(), network.isOnline(), saved, callback);
    }

    @Override
    public void markDone(@NonNull MaintenanceTask task, @NonNull LocalDate doneOn,
            @NonNull Callback<MaintenanceTask> callback) {
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(doneOn, "doneOn");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        DocumentReference ref = db.collection(FirestorePaths.MAINTENANCE).document(task.getId());
        if (!network.isOnline()) {
            MaintenanceTask done = NextDue.markDone(task, doneOn, now);
            WriteBatch batch = db.batch();
            batch.update(ref, MaintenanceTaskMapper.editableMap(done));
            writeAck.deliver(batch.commit(), false, done, callback);
            return;
        }
        db.runTransaction(txn -> {
            DocumentSnapshot snap = txn.get(ref);
            if (!snap.exists() || snap.getData() == null) {
                return null;
            }
            MaintenanceTask done = NextDue.markDone(
                    MaintenanceTaskMapper.fromMap(snap.getId(), snap.getData()), doneOn, now);
            txn.update(ref, MaintenanceTaskMapper.editableMap(done));
            return done;
        }).addOnCompleteListener(t -> {
            if (!t.isSuccessful()) {
                TaskResults.fail(callback, t.getException());
            } else if (t.getResult() == null) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "Task not found")));
            } else {
                callback.onResult(Result.success(t.getResult()));
            }
        });
    }

    @Override
    public void delete(@NonNull String id, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        WriteBatch batch = db.batch();
        batch.delete(db.collection(FirestorePaths.MAINTENANCE).document(id));
        writeAck.deliver(batch.commit(), network.isOnline(), null, callback);
    }

    @Override
    public void seedPresetsIfEmpty(@NonNull Callback<Void> callback) {
        Objects.requireNonNull(callback, "callback");
        if (seedMarker.isSeeded()) {
            // Added or found once already: an empty list now means the owner deleted them.
            callback.onResult(Result.success(null));
            return;
        }
        if (!network.isOnline()) {
            // The cache can be empty on a phone that never listened; only the server can say.
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NETWORK, "The starting tasks can be added when online")));
            return;
        }
        Task<QuerySnapshot> read = db.collection(FirestorePaths.MAINTENANCE).limit(1).get(Source.SERVER);
        read.addOnCompleteListener(t -> {
            if (!t.isSuccessful()) {
                TaskResults.fail(callback, t.getException());
            } else if (!t.getResult().isEmpty()) {
                seedMarker.markSeeded();
                callback.onResult(Result.success(null));
            } else {
                writePresets(callback);
            }
        });
    }

    private void writePresets(Callback<Void> callback) {
        LocalDate today = clock.instant().atZone(ReportRange.ZONE).toLocalDate();
        List<MaintenanceTask> presets = MaintenancePresets.create(today, clock.instant());
        String[] ids = {FirestorePaths.PRESET_FILTER_ID, FirestorePaths.PRESET_SANITATION_ID,
            FirestorePaths.PRESET_UV_ID};
        WriteBatch batch = db.batch();
        for (int i = 0; i < presets.size(); i++) {
            MaintenanceTask preset = presets.get(i).toBuilder().id(ids[i]).build();
            batch.set(db.collection(FirestorePaths.MAINTENANCE).document(ids[i]),
                    MaintenanceTaskMapper.toMap(preset));
        }
        writeAck.<Void>deliver(batch.commit(), true, null, result -> {
            if (result.isSuccess()) {
                seedMarker.markSeeded();
            }
            callback.onResult(result);
        });
    }
}
