package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.DeviceRepository;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;

import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link DeviceRepository} over {@code users/{uid}/devices/{deviceId}}. Both calls
 * are plain writes that wait for the server, so a failure (offline, refused by the rules) is
 * reported; the caller retries on the next app start or token change.
 */
public final class FirestoreDeviceRepository implements DeviceRepository {

    private final FirebaseFirestore db;
    private final AuthRepository auth;

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param auth tells who is signed in, for {@link #unregister}
     */
    @Inject
    public FirestoreDeviceRepository(@NonNull FirebaseFirestore db, @NonNull AuthRepository auth) {
        this.db = Objects.requireNonNull(db, "db");
        this.auth = Objects.requireNonNull(auth, "auth");
    }

    @Override
    public void register(@NonNull DeviceRegistration registration, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(registration, "registration");
        Objects.requireNonNull(callback, "callback");
        TaskResults.deliverVoid(
                deviceRef(registration.getUid(), registration.getDeviceId()).set(DeviceMapper.toMap(registration)),
                callback);
    }

    @Override
    public void unregister(@NonNull String deviceId, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(callback, "callback");
        String uid = auth.currentUid();
        if (uid == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_SIGNED_IN, "Not signed in")));
            return;
        }
        TaskResults.deliverVoid(deviceRef(uid, deviceId).delete(), callback);
    }

    private DocumentReference deviceRef(String uid, String deviceId) {
        return db.collection(FirestorePaths.USERS).document(uid)
                .collection(FirestorePaths.DEVICES).document(deviceId);
    }
}
